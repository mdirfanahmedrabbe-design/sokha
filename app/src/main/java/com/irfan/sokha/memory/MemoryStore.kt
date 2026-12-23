package com.irfan.sokha.memory

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

/**
 * On-device long-term memory store: one small JSON file in the app's private folder.
 * Nothing is uploaded and nothing leaves the phone except the few relevant lines
 * that [MemoryPolicy.promptLines] picks for the current request.
 * Loaded lazily on first use and kept small by [MemoryPolicy.trimMemories] / [MemoryPolicy.trimSessions].
 */
class MemoryStore(context: Context) {
    private val appContext = context.applicationContext
    private val memoryFile = File(appContext.filesDir, "sokha_memory.json")
    private val sessionFile = File(appContext.filesDir, "sokha_sessions.json")

    /** Bumped on every change so Compose screens can recompose. */
    val changes = MutableStateFlow(0)

    private var loaded = false
    private var itemsCache: MutableList<MemoryEntry> = mutableListOf()
    private var sessionsCache: MutableList<SessionSummary> = mutableListOf()

    @Synchronized
    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        itemsCache = try {
            MemoryPolicy.memoriesFromJson(if (memoryFile.exists()) memoryFile.readText() else null).toMutableList()
        } catch (e: Exception) {
            mutableListOf()
        }
        sessionsCache = try {
            MemoryPolicy.sessionsFromJson(if (sessionFile.exists()) sessionFile.readText() else null).toMutableList()
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    @Synchronized
    fun items(): List<MemoryEntry> {
        ensureLoaded()
        return itemsCache.toList()
    }

    @Synchronized
    fun sessions(): List<SessionSummary> {
        ensureLoaded()
        return sessionsCache.toList()
    }

    private fun persistItems() {
        try {
            itemsCache = MemoryPolicy.trimMemories(itemsCache).toMutableList()
            memoryFile.writeText(MemoryPolicy.memoriesToJson(itemsCache))
        } catch (e: Exception) {
            // Keep the in-memory list even if the disk write fails.
        }
        changes.value = changes.value + 1
    }

    private fun persistSessions() {
        try {
            sessionsCache = MemoryPolicy.trimSessions(sessionsCache).toMutableList()
            sessionFile.writeText(MemoryPolicy.sessionsToJson(sessionsCache))
        } catch (e: Exception) {
        }
        changes.value = changes.value + 1
    }

    @Synchronized
    fun add(rawText: String, category: String? = null, pinned: Boolean = false, nowMs: Long = System.currentTimeMillis()): MemoryEntry? {
        val text = MemoryPolicy.capMemoryText(rawText)
        if (text.isEmpty()) return null
        ensureLoaded()
        val existing = itemsCache.firstOrNull { it.text.equals(text, ignoreCase = true) }
        if (existing != null) {
            val updated = existing.copy(updatedAtMs = nowMs, pinned = existing.pinned || pinned)
            itemsCache = itemsCache.map { if (it.id == existing.id) updated else it }.toMutableList()
            persistItems()
            return updated
        }
        var id = "m" + nowMs.toString(36) + (itemsCache.size % 1000)
        if (itemsCache.any { it.id == id }) id += "x"
        val entry = MemoryEntry(
            id = id,
            text = text,
            category = category ?: MemoryPolicy.guessCategory(text),
            pinned = pinned,
            createdAtMs = nowMs,
            updatedAtMs = nowMs,
        )
        itemsCache.add(entry)
        persistItems()
        return entry
    }

    @Synchronized
    fun update(id: String, rawText: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val text = MemoryPolicy.capMemoryText(rawText)
        if (text.isEmpty()) return false
        ensureLoaded()
        val idx = itemsCache.indexOfFirst { it.id == id }
        if (idx < 0) return false
        itemsCache[idx] = itemsCache[idx].copy(text = text, category = MemoryPolicy.guessCategory(text), updatedAtMs = nowMs)
        persistItems()
        return true
    }

    @Synchronized
    fun setPinned(id: String, pinned: Boolean, nowMs: Long = System.currentTimeMillis()): Boolean {
        ensureLoaded()
        val idx = itemsCache.indexOfFirst { it.id == id }
        if (idx < 0) return false
        itemsCache[idx] = itemsCache[idx].copy(pinned = pinned, updatedAtMs = nowMs)
        persistItems()
        return true
    }

    @Synchronized
    fun delete(id: String): Boolean {
        ensureLoaded()
        val removed = itemsCache.removeAll { it.id == id }
        if (removed) persistItems()
        return removed
    }

    @Synchronized
    fun addSession(raw: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val text = MemoryPolicy.capSessionText(raw)
        if (text.isEmpty()) return false
        ensureLoaded()
        var id = "s" + nowMs.toString(36) + (sessionsCache.size % 100)
        if (sessionsCache.any { it.id == id }) id += "x"
        sessionsCache.add(SessionSummary(id, text, nowMs))
        persistSessions()
        return true
    }

    @Synchronized
    fun deleteSession(id: String): Boolean {
        ensureLoaded()
        val removed = sessionsCache.removeAll { it.id == id }
        if (removed) persistSessions()
        return removed
    }

    @Synchronized
    fun clearSessions(): Boolean {
        ensureLoaded()
        val had = sessionsCache.isNotEmpty()
        sessionsCache.clear()
        if (had) persistSessions()
        return had
    }
}

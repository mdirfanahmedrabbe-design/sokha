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
    fun add(rawText: String, category: String? = null, pinned: Boolean = false, nowMs: Long = System.currentTimeMillis(), topic: String = "", project: String = "", tag: String = "", source: String = "", confidence: Int = 100, agentId: String = ""): MemoryEntry? {
        val text = MemoryPolicy.capMemoryText(rawText)
        if (text.isEmpty()) return null
        if (MemoryPolicy.isSensitive(text)) return null
        ensureLoaded()
        val existing = itemsCache.firstOrNull { it.text.equals(text, ignoreCase = true) }
        if (existing != null) {
            val updated = existing.copy(updatedAtMs = nowMs, pinned = existing.pinned || pinned, topic = if (topic.isBlank()) existing.topic else topic, project = if (project.isBlank()) existing.project else project, tag = if (tag.isBlank()) existing.tag else tag, source = if (source.isBlank()) existing.source else source, confidence = if (confidence == 100) existing.confidence else confidence)
            itemsCache = itemsCache.map { if (it.id == existing.id) updated else it }.toMutableList()
            persistItems()
            return updated
        }
        val conflict = itemsCache.any { it.topic == topic && it.project == project && it.topic.isNotBlank() && !it.text.equals(text, ignoreCase = true) }
        var id = "m" + nowMs.toString(36) + (itemsCache.size % 1000)
        if (itemsCache.any { it.id == id }) id += "x"
        val entry = MemoryEntry(
            id = id,
            text = text,
            category = category ?: MemoryPolicy.guessCategory(text),
            pinned = pinned,
            createdAtMs = nowMs,
            updatedAtMs = nowMs,
            topic = topic,
            project = project,
            tag = tag,
            source = source,
            confidence = confidence,
            conflict = conflict,
            agentId = agentId,
        )
        itemsCache.add(entry)
        persistItems()
        return entry
    }

    @Synchronized
    fun update(id: String, rawText: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val text = MemoryPolicy.capMemoryText(rawText)
        if (text.isEmpty()) return false
        if (MemoryPolicy.isSensitive(text)) return false
        ensureLoaded()
        val idx = itemsCache.indexOfFirst { it.id == id }
        if (idx < 0) return false
        val old = itemsCache[idx]
        itemsCache[idx] = old.copy(text = text, category = MemoryPolicy.guessCategory(text), updatedAtMs = nowMs, version = old.version + 1, history = (old.history + old.text).takeLast(20))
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
    fun search(query: String): List<MemoryEntry> = MemoryPolicy.rank(items(), query)

    @Synchronized
    fun correct(id: String, rawText: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val text = MemoryPolicy.capMemoryText(rawText)
        if (text.isEmpty()) return false
        if (MemoryPolicy.isSensitive(text)) return false
        ensureLoaded()
        val idx = itemsCache.indexOfFirst { it.id == id }
        if (idx < 0) return false
        val old = itemsCache[idx]
        val history = (old.history + old.text).takeLast(20)
        itemsCache[idx] = old.copy(text = text, category = MemoryPolicy.guessCategory(text), updatedAtMs = nowMs, version = old.version + 1, history = history)
        persistItems()
        return true
    }

    @Synchronized
    fun restore(id: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        ensureLoaded()
        val idx = itemsCache.indexOfFirst { it.id == id }
        if (idx < 0) return false
        itemsCache[idx] = itemsCache[idx].copy(archived = false, updatedAtMs = nowMs)
        persistItems()
        return true
    }

    @Synchronized
    fun archive(id: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        ensureLoaded()
        val idx = itemsCache.indexOfFirst { it.id == id }
        if (idx < 0) return false
        itemsCache[idx] = itemsCache[idx].copy(archived = true, updatedAtMs = nowMs)
        persistItems()
        return true
    }

    @Synchronized
    fun dedupe(): Int {
        ensureLoaded()
        val seen = mutableSetOf<String>()
        val kept = mutableListOf<MemoryEntry>()
        var removed = 0
        for (m in itemsCache.sortedByDescending { it.updatedAtMs }) {
            val key = m.text.trim().lowercase()
            if (key in seen) { removed++; continue }
            seen.add(key)
            kept.add(m)
        }
        itemsCache = kept.toMutableList()
        persistItems()
        return removed
    }

    @Synchronized
    fun exportBackup(): String {
        ensureLoaded()
        val obj = org.json.JSONObject()
        obj.put("memories", MemoryPolicy.memoriesToJson(itemsCache))
        obj.put("sessions", MemoryPolicy.sessionsToJson(sessionsCache))
        return obj.toString()
    }

    @Synchronized
    fun restoreBackup(raw: String): Boolean {
        return try {
            val obj = org.json.JSONObject(raw)
            val mems = MemoryPolicy.memoriesFromJson(obj.optString("memories", "[]"))
            val sess = MemoryPolicy.sessionsFromJson(obj.optString("sessions", "[]"))
            itemsCache = mems.toMutableList()
            sessionsCache = sess.toMutableList()
            persistItems()
            persistSessions()
            true
        } catch (e: Exception) { false }
    }

    @Synchronized
    fun clearTaskContext() {
        // Drop large transient context; keep durable memories.
        try { sessionsCache.clear() } catch (e: Exception) { }
    }

    @Synchronized
    fun wipeAll(): Boolean {
        // The ONLY path that removes permanent memory ("সব ভুলে যাও").
        ensureLoaded()
        val had = itemsCache.isNotEmpty() || sessionsCache.isNotEmpty()
        itemsCache.clear()
        sessionsCache.clear()
        try { if (memoryFile.exists()) memoryFile.delete() } catch (e: Exception) { }
        try { if (sessionFile.exists()) sessionFile.delete() } catch (e: Exception) { }
        changes.value = changes.value + 1
        return had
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

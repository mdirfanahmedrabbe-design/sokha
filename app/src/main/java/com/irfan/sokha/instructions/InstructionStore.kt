package com.irfan.sokha.instructions

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

/**
 * On-device store for standing instructions ("নির্দেশনা" screen).
 * One small JSON file in the app's private folder, loaded lazily.
 */
class InstructionStore(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "sokha_rules.json")

    val changes = MutableStateFlow(0)

    private var loaded = false
    private var cache: MutableList<StandingRule> = mutableListOf()

    @Synchronized
    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        cache = try {
            if (file.exists()) {
                InstructionPolicy.fromJson(file.readText()).toMutableList()
            } else {
                InstructionPolicy.DEFAULT_RULES.toMutableList()
            }
        } catch (e: Exception) {
            InstructionPolicy.DEFAULT_RULES.toMutableList()
        }
    }

    @Synchronized
    fun rules(): List<StandingRule> {
        ensureLoaded()
        return cache.toList()
    }

    @Synchronized
    fun activeTexts(): List<String> {
        ensureLoaded()
        return InstructionPolicy.activeTexts(cache)
    }

    private fun persist() {
        try {
            cache = InstructionPolicy.trim(cache).toMutableList()
            file.writeText(InstructionPolicy.toJson(cache))
        } catch (e: Exception) {
        }
        changes.value = changes.value + 1
    }

    @Synchronized
    fun add(rawText: String, enabled: Boolean = true, nowMs: Long = System.currentTimeMillis()): StandingRule? {
        val text = InstructionPolicy.capRule(rawText)
        if (text.isEmpty()) return null
        ensureLoaded()
        if (cache.any { it.text.equals(text, ignoreCase = true) }) return null
        if (cache.size >= InstructionPolicy.MAX_RULES) return null
        var id = "r" + nowMs.toString(36) + (cache.size % 1000)
        if (cache.any { it.id == id }) id += "x"
        val rule = StandingRule(id, text, enabled, builtIn = false)
        cache.add(rule)
        persist()
        return rule
    }

    @Synchronized
    fun update(id: String, rawText: String): Boolean {
        val text = InstructionPolicy.capRule(rawText)
        if (text.isEmpty()) return false
        ensureLoaded()
        val idx = cache.indexOfFirst { it.id == id }
        if (idx < 0) return false
        cache[idx] = cache[idx].copy(text = text)
        persist()
        return true
    }

    @Synchronized
    fun setEnabled(id: String, enabled: Boolean): Boolean {
        ensureLoaded()
        val idx = cache.indexOfFirst { it.id == id }
        if (idx < 0) return false
        cache[idx] = cache[idx].copy(enabled = enabled)
        persist()
        return true
    }

    @Synchronized
    fun delete(id: String): Boolean {
        ensureLoaded()
        val removed = cache.removeAll { it.id == id }
        if (removed) persist()
        return removed
    }

    @Synchronized
    fun clearAll(): Boolean {
        ensureLoaded()
        val had = cache.isNotEmpty()
        cache.clear()
        try { if (file.exists()) file.delete() } catch (e: Exception) { }
        changes.value = changes.value + 1
        return had
    }
}

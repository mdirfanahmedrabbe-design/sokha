package com.irfan.sokha.apps

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

/**
 * On-device store for custom app triggers ("অ্যাপ" screen): trigger name -> installed app
 * plus optional saved steps. Small JSON file, loaded lazily.
 */
class AppTriggerStore(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "sokha_apps.json")

    val changes = MutableStateFlow(0)

    private var loaded = false
    private var cache: MutableList<CustomApp> = mutableListOf()

    @Synchronized
    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        cache = try {
            AppTriggerPolicy.fromJson(if (file.exists()) file.readText() else null).toMutableList()
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    @Synchronized
    fun items(): List<CustomApp> {
        ensureLoaded()
        return cache.toList()
    }

    private fun persist() {
        try {
            cache = AppTriggerPolicy.trim(cache).toMutableList()
            file.writeText(AppTriggerPolicy.toJson(cache))
        } catch (e: Exception) {
        }
        changes.value = changes.value + 1
    }

    /** Adds or replaces an app with the same trigger name. */
    @Synchronized
    fun add(trigger: String, packageName: String, appLabel: String, steps: List<String> = emptyList(), nowMs: Long = System.currentTimeMillis()): CustomApp? {
        val t = AppTriggerPolicy.capTrigger(trigger)
        val pkg = packageName.trim()
        if (t.isEmpty() || pkg.isEmpty()) return null
        ensureLoaded()
        cache.removeAll { AppTriggerPolicy.normalize(it.trigger) == AppTriggerPolicy.normalize(t) }
        var id = "a" + nowMs.toString(36) + (cache.size % 1000)
        if (cache.any { it.id == id }) id += "x"
        val app = CustomApp(id, t, pkg, appLabel.trim().ifEmpty { pkg }, AppTriggerPolicy.capSteps(steps), nowMs)
        cache.add(0, app)
        persist()
        return app
    }

    @Synchronized
    fun setSteps(id: String, steps: List<String>): Boolean {
        ensureLoaded()
        val idx = cache.indexOfFirst { it.id == id }
        if (idx < 0) return false
        cache[idx] = cache[idx].copy(steps = AppTriggerPolicy.capSteps(steps))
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
}

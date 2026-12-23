package com.irfan.sokha.schedule

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

/**
 * On-device store for timed tasks ("সময়সূচি" screen). Small JSON file, loaded lazily.
 * Methods are synchronized because the alarm receiver and the WorkManager worker
 * can both touch the store from different threads.
 */
class ScheduleStore(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "sokha_schedule.json")

    val changes = MutableStateFlow(0)

    private var loaded = false
    private var cache: MutableList<ScheduleTask> = mutableListOf()

    companion object {
        const val MAX_TASKS = 50

        /** A second trigger within this window is treated as the same firing (alarm + worker backup). */
        const val DEDUPE_MS = 45_000L
    }

    @Synchronized
    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        cache = try {
            ScheduleCodec.fromJson(if (file.exists()) file.readText() else null).toMutableList()
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    @Synchronized
    fun tasks(): List<ScheduleTask> {
        ensureLoaded()
        return cache.toList()
    }

    @Synchronized
    fun find(id: String): ScheduleTask? {
        ensureLoaded()
        return cache.firstOrNull { it.id == id }
    }

    private fun persist() {
        try {
            file.writeText(ScheduleCodec.toJson(cache))
        } catch (e: Exception) {
        }
        changes.value = changes.value + 1
    }

    @Synchronized
    fun add(parsed: ParsedSchedule, nowMs: Long = System.currentTimeMillis()): ScheduleTask? {
        ensureLoaded()
        if (cache.size >= MAX_TASKS) return null
        var id = "t" + nowMs.toString(36) + (cache.size % 1000)
        if (cache.any { it.id == id }) id += "x"
        val task = ScheduleTask(
            id = id,
            command = parsed.command,
            labelBn = parsed.labelBn,
            labelEn = parsed.labelEn,
            triggerAtMs = parsed.triggerAtMs,
            repeatDaily = parsed.repeatDaily,
            hour = parsed.hour,
            minute = parsed.minute,
            enabled = true,
            reminder = parsed.reminder,
            createdAtMs = nowMs,
        )
        cache.add(task)
        persist()
        return task
    }

    @Synchronized
    fun setEnabled(id: String, enabled: Boolean): ScheduleTask? {
        ensureLoaded()
        val idx = cache.indexOfFirst { it.id == id }
        if (idx < 0) return null
        cache[idx] = cache[idx].copy(enabled = enabled)
        persist()
        return cache[idx]
    }

    @Synchronized
    fun setTrigger(id: String, triggerAtMs: Long): ScheduleTask? {
        ensureLoaded()
        val idx = cache.indexOfFirst { it.id == id }
        if (idx < 0) return null
        cache[idx] = cache[idx].copy(triggerAtMs = triggerAtMs)
        persist()
        return cache[idx]
    }

    @Synchronized
    fun delete(id: String): Boolean {
        ensureLoaded()
        val removed = cache.removeAll { it.id == id }
        if (removed) persist()
        return removed
    }

    /**
     * Marks a task as fired if it is due. Returns the fired task (with the next trigger for
     * daily tasks, or disabled for one-time tasks), or null if disabled or already fired.
     */
    @Synchronized
    fun markFiredIfDue(id: String, nowMs: Long = System.currentTimeMillis()): ScheduleTask? {
        ensureLoaded()
        val idx = cache.indexOfFirst { it.id == id }
        if (idx < 0) return null
        val task = cache[idx]
        if (!task.enabled) return null
        if (task.lastFiredAtMs > 0L && nowMs - task.lastFiredAtMs < DEDUPE_MS) return null
        val updated = if (task.repeatDaily && task.hour in 0..23 && task.minute in 0..59) {
            task.copy(lastFiredAtMs = nowMs, triggerAtMs = ScheduleParser.nextDailyMs(task.hour, task.minute, nowMs))
        } else {
            task.copy(lastFiredAtMs = nowMs, enabled = false)
        }
        cache[idx] = updated
        persist()
        return updated
    }
}

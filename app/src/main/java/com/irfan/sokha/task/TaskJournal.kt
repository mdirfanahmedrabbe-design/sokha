package com.irfan.sokha.task

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class TaskEntry(
    val id: String,
    val asked: String,
    val plan: String = "",
    val result: String = "",
    val durationMs: Long = 0L,
    val errors: String = "",
    val fix: String = "",
    val status: String = "",
    val cacheHit: Boolean = false,
    val atMs: Long = System.currentTimeMillis(),
)

class TaskJournal(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "sokha_tasks.json")

    @Synchronized
    fun list(): List<TaskEntry> = load()

    @Synchronized
    fun queue(asked: String, plan: String = "", nowMs: Long = System.currentTimeMillis()): String {
        val id = "t" + nowMs.toString(36) + (list().size % 1000)
        add(TaskEntry(id = id, asked = asked, plan = plan, status = "queued", atMs = nowMs))
        return id
    }

    @Synchronized
    fun markRunning(id: String): Boolean = update(id, status = "running")

    @Synchronized
    fun complete(id: String, result: String = "", durationMs: Long = 0L, errors: String = "", status: String = "done"): Boolean =
        update(id, result = result, durationMs = durationMs, errors = errors, status = status)

    @Synchronized
    fun add(entry: TaskEntry) {
        val items = load().toMutableList()
        items.add(entry)
        if (items.size > 500) items.removeAt(0)
        persist(items)
    }

    @Synchronized
    fun update(id: String, result: String = "", durationMs: Long = 0L, errors: String = "", fix: String = "", status: String = "", cacheHit: Boolean = false): Boolean {
        val items = load().toMutableList()
        val idx = items.indexOfFirst { it.id == id }
        if (idx < 0) return false
        val old = items[idx]
        items[idx] = old.copy(
            result = if (result.isBlank()) old.result else result,
            durationMs = if (durationMs <= 0L) old.durationMs else durationMs,
            errors = if (errors.isBlank()) old.errors else errors,
            fix = if (fix.isBlank()) old.fix else fix,
            status = if (status.isBlank()) old.status else status,
            cacheHit = cacheHit || old.cacheHit,
        )
        persist(items)
        return true
    }

    @Synchronized
    fun today(): List<TaskEntry> {
        val start = startOfDay(System.currentTimeMillis())
        return load().filter { it.atMs >= start }
    }

    @Synchronized
    fun failed(): List<TaskEntry> = load().filter { it.result.contains("fail", ignoreCase = true) || it.errors.isNotBlank() }

    @Synchronized
    fun exportJson(): String = tasksToJson(load())

    @Synchronized
    fun importJson(raw: String): Boolean = try {
        persist(tasksFromJson(raw)); true
    } catch (e: Exception) { false }

    private fun load(): List<TaskEntry> {
        return try {
            if (!file.exists()) emptyList() else tasksFromJson(file.readText())
        } catch (e: Exception) { emptyList() }
    }

    private fun persist(items: List<TaskEntry>) {
        try { file.writeText(tasksToJson(items)) } catch (e: Exception) { }
    }

    private fun startOfDay(ms: Long): Long {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = ms
        c.set(java.util.Calendar.HOUR_OF_DAY, 0)
        c.set(java.util.Calendar.MINUTE, 0)
        c.set(java.util.Calendar.SECOND, 0)
        c.set(java.util.Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    companion object {
        fun tasksToJson(items: List<TaskEntry>): String {
            val arr = org.json.JSONArray()
            for (t in items) {
                arr.put(org.json.JSONObject()
                    .put("id", t.id)
                    .put("asked", t.asked)
                    .put("plan", t.plan)
                    .put("result", t.result)
                    .put("durationMs", t.durationMs)
                    .put("errors", t.errors)
                    .put("fix", t.fix)
                    .put("status", t.status)
                    .put("cacheHit", t.cacheHit)
                    .put("atMs", t.atMs))
            }
            return arr.toString()
        }

        fun tasksFromJson(raw: String): List<TaskEntry> {
            if (raw.isBlank()) return emptyList()
            return try {
                val arr = org.json.JSONArray(raw)
                val out = mutableListOf<TaskEntry>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val asked = o.optString("asked", "").trim()
                    if (asked.isEmpty()) continue
                    out.add(TaskEntry(
                        id = o.optString("id", "t$i"),
                        asked = asked,
                        plan = o.optString("plan", ""),
                        result = o.optString("result", ""),
                        durationMs = o.optLong("durationMs", 0L),
                        errors = o.optString("errors", ""),
                        fix = o.optString("fix", ""),
                        status = o.optString("status", ""),
                        cacheHit = o.optBoolean("cacheHit", false),
                        atMs = o.optLong("atMs", 0L),
                    ))
                }
                out
            } catch (e: Exception) { emptyList() }
        }
    }
}
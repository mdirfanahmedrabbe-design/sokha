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
    val atMs: Long = System.currentTimeMillis(),
)

class TaskJournal(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "sokha_tasks.json")

    @Synchronized
    fun list(): List<TaskEntry> = load()

    @Synchronized
    fun add(entry: TaskEntry) {
        val items = load().toMutableList()
        items.add(entry)
        if (items.size > 500) items.removeAt(0)
        persist(items)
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
            val arr = JSONArray()
            for (t in items) {
                arr.put(JSONObject()
                    .put("id", t.id)
                    .put("asked", t.asked)
                    .put("plan", t.plan)
                    .put("result", t.result)
                    .put("durationMs", t.durationMs)
                    .put("errors", t.errors)
                    .put("fix", t.fix)
                    .put("atMs", t.atMs))
            }
            return arr.toString()
        }

        fun tasksFromJson(raw: String): List<TaskEntry> {
            if (raw.isBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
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
                        atMs = o.optLong("atMs", 0L),
                    ))
                }
                out
            } catch (e: Exception) { emptyList() }
        }
    }
}
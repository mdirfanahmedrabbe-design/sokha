package com.irfan.sokha.memory

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class LessonEntry(val id: String, val text: String, val atMs: Long = System.currentTimeMillis())

class LessonsStore(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "sokha_lessons.json")
    private val items = mutableListOf<LessonEntry>()

    init {
        try {
            if (file.exists()) {
                val arr = JSONArray(file.readText())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    items.add(LessonEntry(o.optString("id", "l$i"), o.optString("text", ""), o.optLong("atMs", System.currentTimeMillis())))
                }
            }
        } catch (e: Exception) { }
    }

    @Synchronized
    fun add(text: String): LessonEntry? {
        val t = text.trim()
        if (t.isEmpty()) return null
        val entry = LessonEntry("l" + System.currentTimeMillis().toString(36), t)
        items.add(entry)
        persist()
        return entry
    }

    @Synchronized
    fun list(): List<LessonEntry> = items.toList()

    @Synchronized
    fun exportJson(): String {
        val arr = org.json.JSONArray()
        for (e in items) arr.put(org.json.JSONObject().put("id", e.id).put("text", e.text).put("atMs", e.atMs))
        return arr.toString()
    }

    @Synchronized
    fun importJson(raw: String?) {
        items.clear()
        if (raw.isNullOrBlank()) { persist(); return }
        try {
            val arr = org.json.JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                items.add(LessonEntry(o.optString("id", "l$i"), o.optString("text", ""), o.optLong("atMs", System.currentTimeMillis())))
            }
        } catch (e: Exception) { }
        persist()
    }

    private fun persist() {
        try {
            val arr = JSONArray()
            for (e in items) {
                arr.put(JSONObject().put("id", e.id).put("text", e.text).put("atMs", e.atMs))
            }
            file.writeText(arr.toString())
        } catch (e: Exception) { }
    }
}

typealias LessonStore = LessonsStore
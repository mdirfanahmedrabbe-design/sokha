package com.irfan.sokha.notes

import org.json.JSONArray
import org.json.JSONObject

object NotesPolicy {
    fun search(notes: List<Note>, query: String): List<Note> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return notes.toList()
        return notes.filter { it.text.lowercase().contains(q) || it.tag.lowercase().contains(q) }
    }

    fun find(notes: List<Note>, query: String): List<Note> = search(notes, query)

    fun toJson(notes: List<Note>): String {
        val arr = JSONArray()
        for (n in notes) {
            arr.put(JSONObject().put("id", n.id).put("text", n.text).put("tag", n.tag).put("atMs", n.atMs))
        }
        return arr.toString()
    }

    fun fromJson(raw: String?): List<Note> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<Note>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(Note(o.optString("id", "n$i"), o.optString("text", ""), o.optString("tag", ""), o.optLong("atMs", System.currentTimeMillis())))
            }
            out
        } catch (e: Exception) { emptyList() }
    }

    fun parseNote(text: String): String? {
        val n = text.trim()
        if (n.isBlank()) return null
        return n
    }

    fun isNoteCommand(text: String): Boolean {
        val x = text.lowercase()
        return x.contains("নোট") || x.contains("note")
    }
}
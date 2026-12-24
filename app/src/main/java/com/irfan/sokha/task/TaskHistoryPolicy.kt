package com.irfan.sokha.task

import org.json.JSONArray
import org.json.JSONObject

object TaskHistoryPolicy {
    data class Record(
        val id: String,
        val goal: String,
        val steps: List<String> = emptyList(),
        val result: String = "",
        val durationMs: Long = 0L,
        val interrupted: Boolean = false,
        val atMs: Long = System.currentTimeMillis(),
    )

    fun toJson(records: List<Record>): String {
        val arr = JSONArray()
        for (r in records) {
            val o = JSONObject()
            o.put("id", r.id)
            o.put("goal", r.goal)
            val steps = JSONArray()
            for (s in r.steps) steps.put(s)
            o.put("steps", steps)
            o.put("result", r.result)
            o.put("durationMs", r.durationMs)
            o.put("interrupted", r.interrupted)
            o.put("atMs", r.atMs)
            arr.put(o)
        }
        return arr.toString()
    }

    fun fromJson(raw: String?): List<Record> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = mutableListOf<Record>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val stepsArr = o.optJSONArray("steps")
                val steps = mutableListOf<String>()
                if (stepsArr != null) for (j in 0 until stepsArr.length()) steps.add(stepsArr.optString(j))
                out.add(Record(
                    id = o.optString("id"),
                    goal = o.optString("goal"),
                    steps = steps,
                    result = o.optString("result"),
                    durationMs = o.optLong("durationMs", 0L),
                    interrupted = o.optBoolean("interrupted", false),
                    atMs = o.optLong("atMs", 0L),
                ))
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun formatReport(record: Record): String {
        return buildString {
            append("গোল: ").append(record.goal).append("\n")
            append("ধাপ: ").append(record.steps.size).append("\n")
            append("ফল: ").append(record.result).append("\n")
            append("সময়: ").append(record.durationMs / 1000).append("s\n")
            if (record.interrupted) append("থামানো হয়েছে\n")
        }
    }

    fun formatList(records: List<Record>): String {
        if (records.isEmpty()) return "কোনো কাজের ইতিহাস নেই।"
        return records.takeLast(10).joinToString("\n") { "${it.id}: ${it.goal.take(40)}" }
    }
}
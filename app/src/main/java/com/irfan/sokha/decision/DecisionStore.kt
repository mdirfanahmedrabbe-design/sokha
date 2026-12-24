package com.irfan.sokha.decision

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Decision(
    val id: String,
    val question: String,
    val options: List<String> = emptyList(),
    val chosen: String = "",
    val reason: String = "",
    val outcome: String = "",
    val atMs: Long = System.currentTimeMillis(),
)

class DecisionStore(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "sokha_decisions.json")

    @Synchronized
    fun list(): List<Decision> = load()

    @Synchronized
    fun add(d: Decision) {
        val items = load().toMutableList()
        items.add(d)
        if (items.size > 200) items.removeAt(0)
        persist(items)
    }

    @Synchronized
    fun updateOutcome(id: String, outcome: String) {
        val items = load().toMutableList()
        val idx = items.indexOfFirst { it.id == id }
        if (idx >= 0) {
            items[idx] = items[idx].copy(outcome = outcome)
            persist(items)
        }
    }

    private fun load(): List<Decision> {
        return try {
            if (!file.exists()) emptyList() else {
                val arr = JSONArray(file.readText())
                val out = mutableListOf<Decision>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val opts = mutableListOf<String>()
                    val oa = o.optJSONArray("options")
                    if (oa != null) for (j in 0 until oa.length()) opts.add(oa.optString(j))
                    out.add(Decision(
                        id = o.optString("id", "d$i"),
                        question = o.optString("question", ""),
                        options = opts,
                        chosen = o.optString("chosen", ""),
                        reason = o.optString("reason", ""),
                        outcome = o.optString("outcome", ""),
                        atMs = o.optLong("atMs", 0L),
                    ))
                }
                out
            }
        } catch (e: Exception) { emptyList() }
    }

    private fun persist(items: List<Decision>) {
        try {
            val arr = JSONArray()
            for (d in items) {
                val oa = JSONArray()
                for (o in d.options) oa.put(o)
                arr.put(JSONObject()
                    .put("id", d.id)
                    .put("question", d.question)
                    .put("options", oa)
                    .put("chosen", d.chosen)
                    .put("reason", d.reason)
                    .put("outcome", d.outcome)
                    .put("atMs", d.atMs))
            }
            file.writeText(arr.toString())
        } catch (e: Exception) { }
    }
}
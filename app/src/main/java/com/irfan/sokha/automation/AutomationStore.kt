package com.irfan.sokha.automation

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Automation(
    val id: String,
    val name: String,
    val trigger: String, // recurring/condition
    val condition: String = "",
    val command: String,
    val enabled: Boolean = true,
    val lastRunMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
)

class AutomationStore(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "sokha_automations.json")

    @Synchronized
    fun list(): List<Automation> = load()

    @Synchronized
    fun add(a: Automation) {
        val items = load().toMutableList()
        items.add(a)
        if (items.size > 200) items.removeAt(0)
        persist(items)
    }

    @Synchronized
    fun remove(name: String): Boolean {
        val items = load().toMutableList()
        val removed = items.removeAll { it.name.equals(name, ignoreCase = true) }
        if (removed) persist(items)
        return removed
    }

    @Synchronized
    fun setEnabled(name: String, enabled: Boolean): Boolean {
        val items = load().toMutableList()
        val idx = items.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        if (idx < 0) return false
        items[idx] = items[idx].copy(enabled = enabled)
        persist(items)
        return true
    }

    private fun load(): List<Automation> {
        return try {
            if (!file.exists()) emptyList() else {
                val arr = JSONArray(file.readText())
                val out = mutableListOf<Automation>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    out.add(Automation(
                        id = o.optString("id", "u$i"),
                        name = name,
                        trigger = o.optString("trigger", "recurring"),
                        condition = o.optString("condition", ""),
                        command = o.optString("command", ""),
                        enabled = o.optBoolean("enabled", true),
                        lastRunMs = o.optLong("lastRunMs", 0L),
                        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                    ))
                }
                out
            }
        } catch (e: Exception) { emptyList() }
    }

    private fun persist(items: List<Automation>) {
        try {
            val arr = JSONArray()
            for (a in items) {
                arr.put(JSONObject()
                    .put("id", a.id)
                    .put("name", a.name)
                    .put("trigger", a.trigger)
                    .put("condition", a.condition)
                    .put("command", a.command)
                    .put("enabled", a.enabled)
                    .put("lastRunMs", a.lastRunMs)
                    .put("createdAtMs", a.createdAtMs))
            }
            file.writeText(arr.toString())
        } catch (e: Exception) { }
    }
}
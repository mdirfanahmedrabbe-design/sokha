package com.irfan.sokha.audit

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class AuditEntry(
    val id: String,
    val action: String,
    val detail: String = "",
    val atMs: Long = System.currentTimeMillis(),
)

class AuditLog(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "sokha_audit.json")

    @Synchronized
    fun append(action: String, detail: String = "") {
        val items = load().toMutableList()
        items.add(AuditEntry(id = "a" + System.currentTimeMillis().toString(36), action = action, detail = detail, atMs = System.currentTimeMillis()))
        if (items.size > 1000) items.removeAt(0)
        persist(items)
    }

    @Synchronized
    fun list(): List<AuditEntry> = load()

    @Synchronized
    fun recent(n: Int = 20): List<AuditEntry> = load().takeLast(n)

    private fun load(): List<AuditEntry> {
        return try {
            if (!file.exists()) emptyList() else {
                val arr = JSONArray(file.readText())
                val out = mutableListOf<AuditEntry>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    out.add(AuditEntry(
                        id = o.optString("id", "a$i"),
                        action = o.optString("action", ""),
                        detail = o.optString("detail", ""),
                        atMs = o.optLong("atMs", 0L),
                    ))
                }
                out
            }
        } catch (e: Exception) { emptyList() }
    }

    private fun persist(items: List<AuditEntry>) {
        try {
            val arr = JSONArray()
            for (a in items) arr.put(JSONObject().put("id", a.id).put("action", a.action).put("detail", a.detail).put("atMs", a.atMs))
            file.writeText(arr.toString())
        } catch (e: Exception) { }
    }
}
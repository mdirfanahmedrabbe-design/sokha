package com.irfan.sokha.tools

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class CustomTool(
    val name: String,
    val url: String,
    val method: String = "GET",
    val headerKey: String = "",
    val enabled: Boolean = true,
    val lastStatus: String = "",
    val lastCheckedMs: Long = 0L,
)

class CustomToolStore(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "sokha_tools.json")

    @Synchronized
    fun list(): List<CustomTool> = load()

    @Synchronized
    fun find(name: String): CustomTool? = load().firstOrNull { it.name.equals(name, ignoreCase = true) }

    @Synchronized
    fun save(tool: CustomTool) {
        val items = load().toMutableList()
        val idx = items.indexOfFirst { it.name.equals(tool.name, ignoreCase = true) }
        if (idx >= 0) items[idx] = tool else items.add(tool)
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
    fun updateStatus(name: String, status: String) {
        val items = load().toMutableList()
        val idx = items.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        if (idx >= 0) {
            items[idx] = items[idx].copy(lastStatus = status, lastCheckedMs = System.currentTimeMillis())
            persist(items)
        }
    }

    private fun load(): List<CustomTool> {
        return try {
            if (!file.exists()) emptyList() else {
                val arr = JSONArray(file.readText())
                val out = mutableListOf<CustomTool>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    out.add(CustomTool(
                        name = name,
                        url = o.optString("url", ""),
                        method = o.optString("method", "GET"),
                        headerKey = o.optString("headerKey", ""),
                        enabled = o.optBoolean("enabled", true),
                        lastStatus = o.optString("lastStatus", ""),
                        lastCheckedMs = o.optLong("lastCheckedMs", 0L),
                    ))
                }
                out
            }
        } catch (e: Exception) { emptyList() }
    }

    private fun persist(items: List<CustomTool>) {
        try {
            val arr = JSONArray()
            for (t in items) {
                arr.put(JSONObject()
                    .put("name", t.name)
                    .put("url", t.url)
                    .put("method", t.method)
                    .put("headerKey", t.headerKey)
                    .put("enabled", t.enabled)
                    .put("lastStatus", t.lastStatus)
                    .put("lastCheckedMs", t.lastCheckedMs))
            }
            file.writeText(arr.toString())
        } catch (e: Exception) { }
    }
}

object CustomToolCaller {
    fun health(tool: CustomTool, vaultValue: String?): String {
        return try {
            val conn = java.net.URL(tool.url).openConnection() as java.net.HttpURLConnection
            conn.requestMethod = tool.method.ifBlank { "GET" }
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            if (tool.headerKey.isNotBlank() && !vaultValue.isNullOrBlank()) {
                conn.setRequestProperty("Authorization", "Bearer $vaultValue")
            }
            val code = conn.responseCode
            conn.disconnect()
            "HTTP $code"
        } catch (e: Exception) {
            "error: ${e.message ?: "unknown"}"
        }
    }
}
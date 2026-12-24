package com.irfan.sokha.chat

import android.content.Context
import com.irfan.sokha.assistant.ChatMessage
import com.irfan.sokha.assistant.Role
import org.json.JSONArray
import org.json.JSONObject

class ChatHistoryStore(private val context: Context) {
    private val file = context.filesDir.resolve("chat_history.json")

    fun load(): List<ChatMessage> = try {
        if (!file.exists()) emptyList()
        else {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val role = try { Role.valueOf(o.optString("role", "SYSTEM")) } catch (e: Exception) { return@mapNotNull null }
                ChatMessage(
                    id = o.optLong("id", (i + 1).toLong()),
                    role = role,
                    text = o.optString("text", ""),
                    timestampMs = o.optLong("ts", System.currentTimeMillis()),
                )
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun clear() {
        try { if (file.exists()) file.delete() } catch (e: Exception) { }
    }

    fun save(messages: List<ChatMessage>) {
        try {
            val arr = JSONArray()
            for (m in ChatHistoryPolicy.trim(messages)) {
                arr.put(JSONObject().apply {
                    put("id", m.id)
                    put("role", m.role.name)
                    put("text", m.text)
                    put("ts", m.timestampMs)
                })
            }
            file.writeText(arr.toString())
        } catch (e: Exception) {
            // Persistence is best-effort; never crash the chat.
        }
    }
}

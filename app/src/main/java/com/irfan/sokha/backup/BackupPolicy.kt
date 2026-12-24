package com.irfan.sokha.backup

import org.json.JSONArray
import org.json.JSONObject

object BackupPolicy {
    const val FORMAT_VERSION = 2

    data class Settings(
        val language: String = "bn",
        val model: String = "gemini-2.5-flash",
        val sessionMinutes: Int = 10,
        val lightMode: Boolean = false,
        val ttsEnabled: Boolean = true,
        val backgroundWorkEnabled: Boolean = true,
    )

    data class BackupData(
        val version: Int = FORMAT_VERSION,
        val accountId: String = "local",
        val createdAtMs: Long = 0L,
        val memories: String = "[]",
        val sessions: String = "[]",
        val instructions: String = "[]",
        val settings: Settings = Settings(),
        val agentEnabled: List<String> = emptyList(),
        val schedules: String = "[]",
        val expenses: String = "[]",
        val notes: String = "[]",
        val lessons: String = "[]",
        val taskHistory: String = "[]",
    )

    fun toJson(data: BackupData): String {
        val o = JSONObject()
        o.put("version", data.version)
        o.put("accountId", data.accountId)
        o.put("createdAtMs", data.createdAtMs)
        o.put("memories", org.json.JSONArray(data.memories))
        o.put("sessions", org.json.JSONArray(data.sessions))
        o.put("instructions", org.json.JSONArray(data.instructions))
        val s = JSONObject()
        s.put("language", data.settings.language)
        s.put("model", data.settings.model)
        s.put("sessionMinutes", data.settings.sessionMinutes)
        s.put("lightMode", data.settings.lightMode)
        s.put("ttsEnabled", data.settings.ttsEnabled)
        s.put("backgroundWorkEnabled", data.settings.backgroundWorkEnabled)
        o.put("settings", s)
        val ae = JSONArray()
        for (a in data.agentEnabled) ae.put(a)
        o.put("agentEnabled", ae)
        o.put("schedules", org.json.JSONArray(data.schedules))
        o.put("expenses", org.json.JSONArray(data.expenses))
        o.put("notes", org.json.JSONArray(data.notes))
        o.put("lessons", org.json.JSONArray(data.lessons))
        o.put("taskHistory", org.json.JSONArray(data.taskHistory))
        return o.toString()
    }

    fun fromJson(raw: String?): BackupData? {
        if (raw.isNullOrBlank()) return null
        return try {
            val o = JSONObject(raw)
            val v = o.optInt("version", 0)
            if (v < 1) return null
            val settingsObj = o.optJSONObject("settings")
            val settings = Settings(
                language = settingsObj?.optString("language", "bn") ?: "bn",
                model = settingsObj?.optString("model", "gemini-2.5-flash") ?: "gemini-2.5-flash",
                sessionMinutes = settingsObj?.optInt("sessionMinutes", 10) ?: 10,
                lightMode = settingsObj?.optBoolean("lightMode", false) ?: false,
                ttsEnabled = settingsObj?.optBoolean("ttsEnabled", true) ?: true,
                backgroundWorkEnabled = settingsObj?.optBoolean("backgroundWorkEnabled", true) ?: true,
            )
            val ae = o.optJSONArray("agentEnabled")
            val agentList = mutableListOf<String>()
            if (ae != null) for (i in 0 until ae.length()) agentList.add(ae.optString(i))
            BackupData(
                version = v,
                accountId = o.optString("accountId", "local"),
                createdAtMs = o.optLong("createdAtMs", 0L),
                memories = o.optJSONArray("memories")?.toString() ?: "[]",
                sessions = o.optJSONArray("sessions")?.toString() ?: "[]",
                instructions = o.optJSONArray("instructions")?.toString() ?: "[]",
                settings = settings,
                agentEnabled = agentList,
                schedules = o.optJSONArray("schedules")?.toString() ?: "[]",
                expenses = o.optJSONArray("expenses")?.toString() ?: "[]",
                notes = o.optJSONArray("notes")?.toString() ?: "[]",
                lessons = o.optJSONArray("lessons")?.toString() ?: "[]",
                taskHistory = o.optJSONArray("taskHistory")?.toString() ?: "[]",
            )
        } catch (e: Exception) {
            null
        }
    }
}
package com.irfan.sokha.data

class SokhaPrefs(private val context: android.content.Context) {
    private val sp = context.getSharedPreferences("sokha_prefs", android.content.Context.MODE_PRIVATE)

    var language: String
        get() = sp.getString("language", "bn") ?: "bn"
        set(v) = sp.edit().putString("language", v).apply()

    var model: String
        get() = sp.getString("model", "gemini-2.5-flash") ?: "gemini-2.5-flash"
        set(v) = sp.edit().putString("model", v).apply()

    var sessionMinutes: Int
        get() = sp.getInt("session_minutes", 10)
        set(v) = sp.edit().putInt("session_minutes", v).apply()

    var lightMode: Boolean
        get() = sp.getBoolean("light_mode", false)
        set(v) = sp.edit().putBoolean("light_mode", v).apply()

    var ttsEnabled: Boolean
        get() = sp.getBoolean("tts_enabled", true)
        set(v) = sp.edit().putBoolean("tts_enabled", v).apply()

    var backgroundWorkEnabled: Boolean
        get() = sp.getBoolean("background_work", true)
        set(v) = sp.edit().putBoolean("background_work", v).apply()

    var briefingEnabled: Boolean
        get() = sp.getBoolean("briefing_enabled", true)
        set(v) = sp.edit().putBoolean("briefing_enabled", v).apply()

    var briefingHour: Int
        get() = sp.getInt("briefing_hour", 8)
        set(v) = sp.edit().putInt("briefing_hour", v).apply()

    var briefingMinute: Int
        get() = sp.getInt("briefing_minute", 0)
        set(v) = sp.edit().putInt("briefing_minute", v).apply()
}

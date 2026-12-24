package com.irfan.sokha.data

import android.content.Context
import com.irfan.sokha.ai.ApiKey
import com.irfan.sokha.ai.KeyRotation
import kotlinx.coroutines.flow.MutableStateFlow

/** Small SharedPreferences store. All API keys stay on this device. */
class SokhaPrefs(context: Context) {
    private val appContext = context.applicationContext
    private val sp = appContext.getSharedPreferences("sokha_prefs", Context.MODE_PRIVATE)

    /** Light mode default: ON for low-RAM devices or phones with less than 3 GB total RAM. */
    val defaultLightMode: Boolean = run {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        val mi = android.app.ActivityManager.MemoryInfo()
        try { am?.getMemoryInfo(mi) } catch (e: Exception) { }
        com.irfan.sokha.perf.LightModePolicy.shouldEnableByDefault(mi.totalMem, am?.isLowRamDevice == true)
    }

    /** Bumped on every change so Compose screens can recompose. */
    val changes = MutableStateFlow(0)

    /** Keys are also exposed as a flow for the key manager screen. */
    val keysFlow = MutableStateFlow(KeyRotation.fromJson(sp.getString(KEY_KEYS, null)))

    var language: String
        get() = sp.getString(KEY_LANG, "bn") ?: "bn"
        set(value) {
            sp.edit().putString(KEY_LANG, if (value == "en") "en" else "bn").apply()
            bump()
        }

    var model: String
        get() = sp.getString(KEY_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL
        set(value) {
            sp.edit().putString(KEY_MODEL, value).apply()
            bump()
        }

    var sessionMinutes: Int
        get() = sp.getInt(KEY_SESSION_MIN, 10).coerceIn(1, 60)
        set(value) {
            sp.edit().putInt(KEY_SESSION_MIN, value.coerceIn(1, 60)).apply()
            bump()
        }

    var screenshotEnabled: Boolean
        get() = sp.getBoolean(KEY_SCREENSHOT, false)
        set(value) {
            sp.edit().putBoolean(KEY_SCREENSHOT, value).apply()
            bump()
        }

    var wakeWordEnabled: Boolean
        get() = sp.getBoolean(KEY_WAKE_WORD, false)
        set(value) {
            sp.edit().putBoolean(KEY_WAKE_WORD, value).apply()
            bump()
        }


    var briefingEnabled: Boolean
        get() = sp.getBoolean(KEY_BRIEFING, false)
        set(value) {
            sp.edit().putBoolean(KEY_BRIEFING, value).apply()
            bump()
        }

    var briefingHour: Int
        get() = sp.getInt(KEY_BRIEFING_HOUR, 8).coerceIn(0, 23)
        set(value) {
            sp.edit().putInt(KEY_BRIEFING_HOUR, value.coerceIn(0, 23)).apply()
            bump()
        }

    var briefingMinute: Int
        get() = sp.getInt(KEY_BRIEFING_MIN, 0).coerceIn(0, 59)
        set(value) {
            sp.edit().putInt(KEY_BRIEFING_MIN, value.coerceIn(0, 59)).apply()
            bump()
        }


    /** "হালকা মোড (2 GB RAM)": smaller screenshots, shorter history, lower memory use. */
    var lightMode: Boolean
        get() = sp.getBoolean(KEY_LIGHT, defaultLightMode)
        set(value) {
            sp.edit().putBoolean(KEY_LIGHT, value).apply()
            bump()
        }

    var ttsEnabled: Boolean
        get() = sp.getBoolean(KEY_TTS, true)
        set(value) {
            sp.edit().putBoolean(KEY_TTS, value).apply()
            bump()
        }

    var backgroundWorkEnabled: Boolean
        get() = sp.getBoolean(KEY_BG_WORK, true)
        set(value) {
            sp.edit().putBoolean(KEY_BG_WORK, value).apply()
            bump()
        }

    var onboardingDone: Boolean
        get() = sp.getBoolean(KEY_ONBOARDING, false)
        set(value) {
            sp.edit().putBoolean(KEY_ONBOARDING, value).apply()
            bump()
        }

    var currentKeyId: String?
        get() = sp.getString(KEY_CURRENT, null)
        set(value) {
            sp.edit().putString(KEY_CURRENT, value).apply()
            bump()
        }

    var keys: List<ApiKey>
        get() = keysFlow.value
        set(value) {
            sp.edit().putString(KEY_KEYS, KeyRotation.toJson(value)).apply()
            keysFlow.value = value
            bump()
        }

    fun hasUsableKey(nowMs: Long = System.currentTimeMillis()): Boolean =
        KeyRotation.pick(keys, currentKeyId, nowMs) != null

    private fun bump() {
        changes.value = changes.value + 1
    }

    companion object {
        const val DEFAULT_MODEL = "gemini-2.5-flash"
        val MODELS = listOf(
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite",
            "gemini-2.0-flash",
            "gemini-2.0-flash-lite",
        )
        private const val KEY_BRIEFING = "briefing_enabled"
        private const val KEY_BRIEFING_HOUR = "briefing_hour"
        private const val KEY_BRIEFING_MIN = "briefing_minute"
        private const val KEY_LANG = "language"
        private const val KEY_MODEL = "model"
        private const val KEY_SESSION_MIN = "session_minutes"
        private const val KEY_SCREENSHOT = "screenshot_enabled"
        private const val KEY_WAKE_WORD = "wake_word_enabled"
        private const val KEY_TTS = "tts_enabled"
        private const val KEY_BG_WORK = "background_work_enabled"
        private const val KEY_LIGHT = "light_mode"
        private const val KEY_ONBOARDING = "onboarding_done"
        private const val KEY_KEYS = "gemini_keys"
        private const val KEY_CURRENT = "current_key_id"
    }
}

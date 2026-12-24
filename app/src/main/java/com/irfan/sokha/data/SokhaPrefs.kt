package com.irfan.sokha.data

import android.content.Context
import com.irfan.sokha.ai.ApiKey
import com.irfan.sokha.ai.KeyRotation
import kotlinx.coroutines.flow.MutableStateFlow

class SokhaPrefs(context: Context) {
    private val appContext = context.applicationContext
    private val sp = appContext.getSharedPreferences("sokha_prefs", Context.MODE_PRIVATE)

    val defaultLightMode: Boolean = run {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        val mi = android.app.ActivityManager.MemoryInfo()
        try { am?.getMemoryInfo(mi) } catch (e: Exception) { }
        com.irfan.sokha.perf.LightModePolicy.shouldEnableByDefault(mi.totalMem, am?.isLowRamDevice == true)
    }

    val changes = MutableStateFlow(0)
    val keysFlow = MutableStateFlow(KeyRotation.fromJson(sp.getString(KEY_KEYS, null)))

    var language: String
        get() = sp.getString(KEY_LANG, "bn") ?: "bn"
        set(value) { sp.edit().putString(KEY_LANG, if (value == "en") "en" else "bn").apply(); bump() }

    var model: String
        get() = sp.getString(KEY_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL
        set(value) { sp.edit().putString(KEY_MODEL, value).apply(); bump() }

    var sessionMinutes: Int
        get() = sp.getInt(KEY_SESSION_MIN, 10).coerceIn(1, 60)
        set(value) { sp.edit().putInt(KEY_SESSION_MIN, value.coerceIn(1, 60)).apply(); bump() }

    var screenshotEnabled: Boolean
        get() = sp.getBoolean(KEY_SCREENSHOT, false)
        set(value) { sp.edit().putBoolean(KEY_SCREENSHOT, value).apply(); bump() }

    var wakeWordEnabled: Boolean
        get() = sp.getBoolean(KEY_WAKE_WORD, false)
        set(value) { sp.edit().putBoolean(KEY_WAKE_WORD, value).apply(); bump() }

    var briefingEnabled: Boolean
        get() = sp.getBoolean(KEY_BRIEFING, false)
        set(value) { sp.edit().putBoolean(KEY_BRIEFING, value).apply(); bump() }

    var briefingHour: Int
        get() = sp.getInt(KEY_BRIEFING_HOUR, 8).coerceIn(0, 23)
        set(value) { sp.edit().putInt(KEY_BRIEFING_HOUR, value.coerceIn(0, 23)).apply(); bump() }

    var briefingMinute: Int
        get() = sp.getInt(KEY_BRIEFING_MIN, 0).coerceIn(0, 59)
        set(value) { sp.edit().putInt(KEY_BRIEFING_MIN, value.coerceIn(0, 59)).apply(); bump() }

    var popupAvatarEnabled: Boolean
        get() = sp.getBoolean(KEY_POPUP_AVATAR, true)
        set(value) { sp.edit().putBoolean(KEY_POPUP_AVATAR, value).apply(); bump() }

    var popupVoiceEnabled: Boolean
        get() = sp.getBoolean(KEY_POPUP_VOICE, true)
        set(value) { sp.edit().putBoolean(KEY_POPUP_VOICE, value).apply(); bump() }

    var popupVoiceSpeed: Float
        get() = sp.getFloat(KEY_POPUP_VOICE_SPEED, 1.0f)
        set(value) { sp.edit().putFloat(KEY_POPUP_VOICE_SPEED, value).apply(); bump() }

    var cameraEnabled: Boolean
        get() = sp.getBoolean(KEY_CAMERA, false)
        set(value) { sp.edit().putBoolean(KEY_CAMERA, value).apply(); bump() }

    var touchBlockEnabled: Boolean
        get() = sp.getBoolean(KEY_TOUCH_BLOCK, true)
        set(value) { sp.edit().putBoolean(KEY_TOUCH_BLOCK, value).apply(); bump() }

    var speakEveryStepEnabled: Boolean
        get() = sp.getBoolean(KEY_SPEAK_STEP, true)
        set(value) { sp.edit().putBoolean(KEY_SPEAK_STEP, value).apply(); bump() }

    var popupX: Int
        get() = sp.getInt(KEY_POPUP_X, 8)
        set(value) { sp.edit().putInt(KEY_POPUP_X, value).apply(); bump() }

    var popupY: Int
        get() = sp.getInt(KEY_POPUP_Y, 140)
        set(value) { sp.edit().putInt(KEY_POPUP_Y, value).apply(); bump() }

    var popupWidth: Int
        get() = sp.getInt(KEY_POPUP_W, 320)
        set(value) { sp.edit().putInt(KEY_POPUP_W, value).apply(); bump() }

    var popupHeight: Int
        get() = sp.getInt(KEY_POPUP_H, 240)
        set(value) { sp.edit().putInt(KEY_POPUP_H, value).apply(); bump() }

    var lightMode: Boolean
        get() = sp.getBoolean(KEY_LIGHT, defaultLightMode)
        set(value) { sp.edit().putBoolean(KEY_LIGHT, value).apply(); bump() }

    var ttsEnabled: Boolean
        get() = sp.getBoolean(KEY_TTS, true)
        set(value) { sp.edit().putBoolean(KEY_TTS, value).apply(); bump() }

    var backgroundWorkEnabled: Boolean
        get() = sp.getBoolean(KEY_BG_WORK, true)
        set(value) { sp.edit().putBoolean(KEY_BG_WORK, value).apply(); bump() }

    var onboardingDone: Boolean
        get() = sp.getBoolean(KEY_ONBOARDING, false)
        set(value) { sp.edit().putBoolean(KEY_ONBOARDING, value).apply(); bump() }

    var currentKeyId: String?
        get() = sp.getString(KEY_CURRENT, null)
        set(value) { sp.edit().putString(KEY_CURRENT, value).apply(); bump() }

    var keys: List<ApiKey>
        get() = keysFlow.value
        set(value) { sp.edit().putString(KEY_KEYS, KeyRotation.toJson(value)).apply(); keysFlow.value = value; bump() }

    fun hasUsableKey(nowMs: Long = System.currentTimeMillis()): Boolean =
        KeyRotation.pick(keys, currentKeyId, nowMs) != null

    private fun bump() { changes.value = changes.value + 1 }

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
        private const val KEY_POPUP_AVATAR = "popup_avatar"
        private const val KEY_POPUP_VOICE = "popup_voice"
        private const val KEY_POPUP_VOICE_SPEED = "popup_voice_speed"
        private const val KEY_CAMERA = "popup_camera"
        private const val KEY_TOUCH_BLOCK = "popup_touch_block"
        private const val KEY_SPEAK_STEP = "popup_speak_step"
        private const val KEY_POPUP_X = "popup_x"
        private const val KEY_POPUP_Y = "popup_y"
        private const val KEY_POPUP_W = "popup_w"
        private const val KEY_POPUP_H = "popup_h"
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
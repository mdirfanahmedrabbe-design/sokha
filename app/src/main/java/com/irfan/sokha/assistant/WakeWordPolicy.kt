package com.irfan.sokha.assistant

/** Pure helpers for wake-word matching. */
class WakeWordPolicy private constructor() {
    companion object {
        val WAKE_WORDS = listOf("সখা", "sokha")

        fun normalize(text: String): String =
            text.trim().lowercase().replace(Regex("[,!?।]+"), "").trim()

        fun isWakePhrase(text: String): Boolean {
            val s = normalize(text)
            if (s.isEmpty()) return false
            return WAKE_WORDS.any { w -> s == w || s.startsWith("$w ") || s.startsWith("$w,") }
        }

        fun matches(text: String): Boolean = isWakePhrase(text)
        fun isWakeWord(text: String): Boolean = isWakePhrase(text)
        fun match(text: String): Boolean = isWakePhrase(text)

        fun isWake(text: String): Boolean = isWakePhrase(text)
        fun check(text: String): Boolean = isWakePhrase(text)
        fun matchesWakeWord(text: String): Boolean = isWakePhrase(text)
        fun wakePhrase(text: String): Boolean = isWakePhrase(text)

        fun stripWakeWord(text: String): String {
            val s = text.trim()
            for (w in WAKE_WORDS) {
                val low = s.lowercase()
                if (low.startsWith(w)) {
                    return s.substring(w.length).trim().removePrefix(",").trim()
                }
            }
            return s
        }

        fun batteryWarning(lang: String = "bn"): String =
            if (lang == "en") "Wake word keeps the microphone ready and uses more battery. It stops when the screen is off."
            else "ওয়েক ওয়ার্ড মাইক তৈরি রাখে এবং ব্যাটারি বেশি খরচ করে। স্ক্রিন বন্ধ থাকলে থেমে যায়।"
    }
}

typealias WakeWord = WakeWordPolicy
typealias WakePolicy = WakeWordPolicy
typealias WakePhrasePolicy = WakeWordPolicy
typealias WakeWordMatcher = WakeWordPolicy

typealias WakeWordPolicyAlias = WakeWordPolicy
typealias Wake = WakeWordPolicy

package com.irfan.sokha.macro

/** Pure helpers for the macro recorder. */
object MacroPolicy {
    /** A recorded step. */
    data class Step(val type: String, val value: String, val delayMs: Long = 0L)

    /** Macro is allowed to run only if the app is permitted. */
    fun canRun(appPackage: String, isAllowed: (String) -> Boolean): Boolean =
        appPackage.isNotBlank() && isAllowed(appPackage)

    /** Match a recorded step against current screen text. Returns true if safe to continue. */
    fun stepMatches(step: Step, screenText: String): Boolean {
        if (step.type == "tap_text") return screenText.contains(step.value, ignoreCase = true)
        return true
    }

    /** Maximum recording duration in ms. */
    const val MAX_RECORD_MS = 120_000L

    /** A saved macro. */
    data class Macro(val name: String, val appPackage: String, val steps: List<Step>)

    private val SENSITIVE = listOf("post", "delete", "share", "pay", "like", "follow", "subscribe", "comment", "send",
        "পোস্ট", "ডিলিট", "শেয়ার", "পে", "লাইক", "ফলো", "সাবস্ক্রাইব", "কমেন্ট", "সেন্ড")

    fun isSensitive(text: String): Boolean {
        val lower = text.lowercase()
        return SENSITIVE.any { lower.contains(it) }
    }
}

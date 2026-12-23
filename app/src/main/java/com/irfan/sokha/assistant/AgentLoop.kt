package com.irfan.sokha.assistant

/**
 * Pure rules for the multi-step agent loop: at most 5 steps per command, a visible
 * "ধাপ ১/৫" progress label, and a stuck check when the screen stops changing.
 */
object AgentLoopPolicy {
    const val MAX_STEPS = 5

    /** After this many steps in a row with an unchanged screen, stop and tell the user. */
    const val STUCK_LIMIT = 2

    fun progressLabel(step: Int, lang: String): String {
        val s = step.coerceIn(1, MAX_STEPS)
        return if (lang == "en") "Step $s/$MAX_STEPS"
        else "ধাপ ${OfflineCommandParser.toBengaliDigits(s.toString())}/${OfflineCommandParser.toBengaliDigits(MAX_STEPS.toString())}"
    }

    fun isStuck(unchangedSteps: Int): Boolean = unchangedSteps >= STUCK_LIMIT

    fun stuckMessage(lang: String): String = if (lang == "en") {
        "Sorry, I could not finish this task. The screen did not change — please try it yourself."
    } else {
        "দুঃখিত, আমি এই কাজটি শেষ করতে পারিনি। স্ক্রিনে পরিবর্তন আসছিল না — আপনি নিজে চেষ্টা করুন।"
    }
}

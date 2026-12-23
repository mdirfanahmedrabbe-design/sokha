package com.irfan.sokha.macro

import android.content.Context
import com.irfan.sokha.assistant.UiAutomation
import kotlinx.coroutines.delay

/**
 * Replays a recorded macro step by step.
 * Stops if the package no longer matches or a node is missing.
 * Calls the confirmation gate before sensitive actions.
 */
class MacroPlayer(private val context: Context) {

    data class Result(val success: Boolean, val message: String)

    private val sensitiveWords = listOf("post", "delete", "share", "pay", "like", "follow", "subscribe", "comment", "send",
        "পোস্ট", "ডিলিট", "শেয়ার", "পে", "লাইক", "ফলো", "সাবস্ক্রাইব", "কমেন্ট", "সেন্ড")

    fun isSensitive(text: String): Boolean {
        val lower = text.lowercase()
        return sensitiveWords.any { lower.contains(it) }
    }

    suspend fun play(macro: MacroPolicy.Macro, isAllowed: (String) -> Boolean, confirm: suspend (String) -> Boolean): Result {
        if (!MacroPolicy.canRun(macro.appPackage, isAllowed)) {
            return Result(false, "এই অ্যাপে ম্যাক্রো চালানোর অনুমতি নেই।")
        }
        for (step in macro.steps) {
            if (step.type == "wait") {
                delay(step.delayMs.coerceIn(100, 5000))
                continue
            }
            if (step.type == "tap_text") {
                if (isSensitive(step.value)) {
                    val ok = confirm("‘${step.value}’ চাপতে হলে ‘হ্যাঁ’ বলুন।")
                    if (!ok) return Result(false, "বাতিল করা হয়েছে।")
                }
                val found = UiAutomation.tapText(step.value)
                if (!found) return Result(false, "‘${step.value}’ খুঁজে পাইনি — ম্যাক্রো থামল।")
                delay(step.delayMs.coerceIn(100, 5000))
            }
        }
        return Result(true, "ম্যাক্রো শেষ হয়েছে।")
    }
}

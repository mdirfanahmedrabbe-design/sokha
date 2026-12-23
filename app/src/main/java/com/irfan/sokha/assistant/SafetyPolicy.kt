package com.irfan.sokha.assistant

/** Yes/no detection for the spoken confirmation step. */
object ConfirmParser {
    private val yesPhrases = listOf(
        "হ্যাঁ", "হ্যা", "হাঁ", "জি", "জী", "ঠিক আছে", "করো", "পাঠাও", "পাঠিয়ে দাও", "সেন্ড কর", "সেন্ড করো",
        "হ্যাঁ পাঠাও", "হ্যাঁ করো", "হ্যাঁ ঠিক আছে", "কনফার্ম", "ওকে",
    )
    private val noPhrases = listOf(
        "না", "না না", "থাক", "থাক না", "বাতিল", "বাতিল করো", "করো না", "পাঠিও না", "পাঠাবে না", "চাই না", "লাগবে না",
    )
    private val yesWords = setOf("yes", "yeah", "yep", "yup", "ok", "okay", "sure", "confirm", "send", "do", "go", "proceed", "correct", "right")
    private val noWords = setOf("no", "nope", "nah", "cancel", "stop", "abort", "dont", "don't", "never")

    fun isYes(raw: String): Boolean {
        val s = OfflineCommandParser.normalize(raw)
        if (s.isEmpty()) return false
        if (isNo(s)) return false
        if (noPhrases.any { s == it || s.startsWith("$it ") || s.endsWith(" $it") }) return false
        if (yesPhrases.any { s == it || s.startsWith("$it ") || s.endsWith(" $it") || s.contains(it) }) return true
        val words = s.split(" ").filter { it.isNotBlank() }
        return words.any { it in yesWords }
    }

    fun isNo(raw: String): Boolean {
        val s = OfflineCommandParser.normalize(raw)
        if (s.isEmpty()) return false
        if (noPhrases.any { s == it || s.startsWith("$it ") || s.endsWith(" $it") || s.contains(it) }) return true
        val words = s.split(" ").filter { it.isNotBlank() }
        return words.any { it in noWords }
    }
}

/**
 * Hard guard for risky UI actions. Any tap on a node whose label looks like send / order /
 * pay / delete / book / post / comment / follow must be confirmed by the user on screen,
 * whatever the model says.
 */
object SafetyPolicy {
    private val keywords = listOf(
        "send", "send now", "place order", "buy now", "pay", "payment", "checkout", "confirm order",
        "order now", "purchase", "transfer", "delete", "uninstall", "book now", "book ticket",
        "top up", "recharge", "withdraw", "send money", "submit order", "complete order", "confirm payment",
        "পাঠাও", "পাঠান", "পাঠিয়ে দাও", "পাঠিয়ে দাও", "সেন্ড", "সেন্ড কর", "অর্ডার", "অর্ডার কর", "পেমেন্ট", "পরিশোধ",
        "কিনুন", "কিনো", "কিনে", "বিকাশ", "নগদ", "রকেট", "টাকা পাঠ", "কনফার্ম", "নিশ্চিত কর", "ডিলিট", "মুছে ফেল",
        "বুক করুন", "বুকিং", "রিচার্জ", "উত্তোলন", "টাকা দিন", "টাকা দিন", "সাবমিট", "কনফার্ম অর্ডার",
        // Social actions always need the user's yes/no first.
        "post", "publish", "tweet", "comment", "reply", "follow", "subscribe", "share", "upload",
        "পোস্ট", "কমেন্ট", "শেয়ার", "ফলো", "সাবস্ক্রাইব", "রিপোস্ট", "উত্তর দাও",
    )

    fun isSensitive(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val s = OfflineCommandParser.normalize(text)
        return keywords.any { s.contains(it) }
    }
}

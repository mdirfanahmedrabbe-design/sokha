package com.irfan.sokha.vault

object OtpExtractor {
    private val codeRegex = Regex("(?<!\\d)(\\d{4,8})(?!\\d)")

    fun extractCode(text: String): String? = codeRegex.find(text)?.groupValues?.get(1)

    fun extractLatest(messages: List<String>): String? {
        for (m in messages.asReversed()) {
            extractCode(m)?.let { return it }
        }
        return null
    }
}
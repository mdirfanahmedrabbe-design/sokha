package com.irfan.sokha.briefing

object BriefingPolicy {
    data class Input(
        val reminders: List<String> = emptyList(),
        val tasks: List<String> = emptyList(),
        val todayExpense: Int = 0,
        val battery: String = "",
        val storage: String = "",
    )

    fun buildBriefing(input: Input, lang: String = "bn"): String {
        val bn = lang != "en"
        val sb = StringBuilder()
        if (bn) sb.append("সকালের ব্রিফিং\n") else sb.append("Morning briefing\n")
        if (input.reminders.isNotEmpty()) {
            sb.append(if (bn) "রিমাইন্ডার: " else "Reminders: ")
            sb.append(input.reminders.joinToString(", "))
            sb.append("\n")
        }
        if (input.tasks.isNotEmpty()) {
            sb.append(if (bn) "বাকি কাজ: " else "Pending tasks: ")
            sb.append(input.tasks.joinToString(", "))
            sb.append("\n")
        }
        sb.append(if (bn) "আজকের খরচ: ${input.todayExpense} টাকা\n" else "Today's expense: ${input.todayExpense}\n")
        if (input.battery.isNotBlank()) sb.append(input.battery).append("\n")
        if (input.storage.isNotBlank()) sb.append(input.storage).append("\n")
        return sb.toString().trim()
    }

    fun buildBriefing(reminders: List<String>, tasks: List<String>, todayExpense: Int, battery: String, storage: String, lang: String = "bn"): String =
        buildBriefing(Input(reminders, tasks, todayExpense, battery, storage), lang)

    fun buildText(reminders: List<String>, tasks: List<String>, todayExpense: Int, battery: String, storage: String, lang: String = "bn"): String =
        buildBriefing(reminders, tasks, todayExpense, battery, storage, lang)

    fun build(reminders: List<String>, tasks: List<String>, todayExpense: Int, battery: String, storage: String, lang: String = "bn"): String =
        buildBriefing(reminders, tasks, todayExpense, battery, storage, lang)

    fun text(input: Input, lang: String = "bn"): String = buildBriefing(input, lang)
}

typealias MorningBriefingPolicy = BriefingPolicy

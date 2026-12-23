package com.irfan.sokha.planning

object PlanPolicy {
    const val MAX_REPLANS = 1

    fun shouldReplan(attempt: Int, screenChanged: Boolean): Boolean =
        attempt < MAX_REPLANS && !screenChanged

    fun isGoalDone(previousScreen: String, currentScreen: String, expectedChanged: Boolean = true): Boolean =
        if (expectedChanged) previousScreen != currentScreen else currentScreen.isNotBlank()

    fun replanHint(lang: String): String =
        if (lang == "en") "Try a different route: use search instead of scrolling, or another app."
        else "ভিন্ন পথ নিন: স্ক্রলের বদলে সার্চ ব্যবহার করুন, বা অন্য অ্যাপ ব্যবহার করুন।"

    fun stuckMessage(lang: String, where: String): String =
        if (lang == "en") "I got stuck at: $where" else "আমি এখানে আটকে গেছি: $where"

    fun planCard(plan: String): String = plan
}
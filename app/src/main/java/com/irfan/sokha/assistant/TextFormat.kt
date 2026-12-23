package com.irfan.sokha.assistant

import java.util.Calendar

/** Bengali / English spoken replies for time and date. */
object TextFormat {
    private val bnMonths = arrayOf("জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর")
    private val bnWeekdays = arrayOf("রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার")
    private val enMonths = arrayOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    private val enWeekdays = arrayOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

    private fun bn(hour24: Int): String = when (hour24) {
        in 0..3 -> "রাত"
        in 4..5 -> "ভোর"
        in 6..11 -> "সকাল"
        in 12..15 -> "দুপুর"
        in 16..17 -> "বিকাল"
        in 18..19 -> "সন্ধ্যা"
        else -> "রাত"
    }

    fun timeReply(lang: String, cal: Calendar): String {
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val min = cal.get(Calendar.MINUTE)
        val h12 = if (hour24 % 12 == 0) 12 else hour24 % 12
        val mm = if (min < 10) "0$min" else "$min"
        return if (lang == "en") {
            val ampm = if (hour24 < 12) "AM" else "PM"
            "It is $h12:$mm $ampm."
        } else {
            "এখন ${bn(hour24)} ${OfflineCommandParser.toBengaliDigits(h12.toString())}:${OfflineCommandParser.toBengaliDigits(mm)}।"
        }
    }

    fun dateReply(lang: String, cal: Calendar): String {
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = cal.get(Calendar.MONTH)
        val year = cal.get(Calendar.YEAR)
        val wd = cal.get(Calendar.DAY_OF_WEEK) - 1
        return if (lang == "en") {
            "Today is ${enWeekdays[wd]}, $day ${enMonths[month]} $year."
        } else {
            "আজ ${OfflineCommandParser.toBengaliDigits(day.toString())} ${bnMonths[month]} ${OfflineCommandParser.toBengaliDigits(year.toString())}, ${bnWeekdays[wd]}।"
        }
    }
}

package com.irfan.sokha.schedule

import com.irfan.sokha.assistant.OfflineCommandParser
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** A saved timed task. "প্রতিদিন সকাল ৮টায় খবর পড়ো" -> repeatDaily = true, hour = 8. */
data class ScheduleTask(
    val id: String,
    val command: String,
    val labelBn: String,
    val labelEn: String,
    val triggerAtMs: Long,
    val repeatDaily: Boolean = false,
    val hour: Int = -1,
    val minute: Int = -1,
    val enabled: Boolean = true,
    val reminder: Boolean = false,
    val createdAtMs: Long = 0L,
    val lastFiredAtMs: Long = 0L,
)

/** Result of parsing a spoken schedule phrase. */
data class ParsedSchedule(
    val command: String,
    val triggerAtMs: Long,
    val repeatDaily: Boolean,
    val hour: Int,
    val minute: Int,
    val labelBn: String,
    val labelEn: String,
    val reminder: Boolean = false,
)

/**
 * Pure Bengali/English schedule parser: "প্রতিদিন সকাল ৮টায় খবর পড়ো",
 * "৩টায় মাকে ফোন করো", "১০ মিনিট পরে আমাকে মনে করাও". No Android imports.
 */
object ScheduleParser {

    private const val PERIOD_WORDS =
        "সকালে|সকাল|ভোরে|ভোর|দুপুরে|দুপুর|বিকালে|বিকাল|বিকেলে|বিকেল|সন্ধ্যায়|সন্ধ্যা|সন্ধে|রাতে|রাত|morning|noon|afternoon|evening|night"

    /** Time with an explicit clock marker: "8টা", "8টায়", "8:30", "8 ta", plus optional "30 মিনিট". */
    private val clockUnitRe = Regex(
        "(?:(?:$PERIOD_WORDS)\\s*)?(\\d{1,2})\\s*(?::\\s*(\\d{2})|টা(?:য়|র|য়)?|টে|টা|ta)(?:\\s*(\\d{1,2})\\s*(?:মিনিট|minutes?|mins?))?"
    )

    /** Period word plus a bare hour: "সকাল ৮". */
    private val periodHourRe = Regex(
        "($PERIOD_WORDS)\\s*(\\d{1,2})(?:\\s*(\\d{1,2})\\s*(?:মিনিট|minutes?|mins?))?"
    )

    private val ampmRe = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)")

    private val relBnRe = Regex("(\\d{1,3})\\s*(মিনিটের|মিনিট|ঘণ্টার|ঘণ্টা|ঘন্টার|ঘন্টা|সেকেন্ড)\\s*(পরে|পর)")
    private val relEnRe = Regex("(?:in|after)\\s+(\\d{1,3})\\s*(minutes?|mins?|hours?|hrs?|seconds?|secs?)")
    private val relEnRe2 = Regex("(\\d{1,3})\\s*(minutes?|mins?|hours?|hrs?|seconds?|secs?)\\s*(?:later|after)")

    private val dailyRe = Regex("^(প্রতিদিন|প্রতি দিন|রোজ|daily|every day|everyday|every)\\s+")

    data class ClockTime(val hour: Int, val minute: Int, val matched: String)

    private data class Relative(val ms: Long, val matched: String, val labelBn: String, val labelEn: String)

    /** True for the reminder command that a timed reminder starts when the notification is tapped. */
    fun isReminderCommand(raw: String): Boolean {
        val s = OfflineCommandParser.normalize(raw)
        if (s.isEmpty()) return false
        return s.startsWith("আমাকে মনে করাও") || s.startsWith("আমাকে মনে করিয়ে") ||
            s.startsWith("মনে করাও") || s.startsWith("মনে করিয়ে") ||
            s == "remind me" || s.startsWith("remind me") || s == "reminder"
    }

    /** Parses a clock time from a phrase. Returns null when there is no clear clock marker. */
    fun parseClock(text: String): ClockTime? {
        val s = OfflineCommandParser.normalize(text)
        if (s.isEmpty()) return null

        val ampm = ampmRe.find(s)
        if (ampm != null) {
            var h = ampm.groupValues[1].toIntOrNull() ?: return null
            val m = ampm.groupValues[2].toIntOrNull() ?: 0
            if (h !in 1..12 || m !in 0..59) return null
            val pm = ampm.groupValues[3].startsWith("p")
            if (pm && h < 12) h += 12
            if (!pm && h == 12) h = 0
            return ClockTime(h, m, ampm.value)
        }

        val withMarker = clockUnitRe.find(s)
        val withPeriod = if (withMarker == null) periodHourRe.find(s) else null
        val hour: Int
        val minute: Int
        val matched: String
        if (withMarker != null) {
            hour = withMarker.groupValues[1].toIntOrNull() ?: return null
            minute = withMarker.groupValues[2].toIntOrNull() ?: withMarker.groupValues[3].toIntOrNull() ?: 0
            matched = withMarker.value
        } else if (withPeriod != null) {
            hour = withPeriod.groupValues[2].toIntOrNull() ?: return null
            minute = withPeriod.groupValues[3].toIntOrNull() ?: 0
            matched = withPeriod.value
        } else {
            return null
        }
        if (minute !in 0..59) return null

        var h = hour
        val hasAm = matched.contains("সকাল") || matched.contains("ভোর") || matched.contains("morning")
        val hasNoon = matched.contains("দুপুর") || matched.contains("noon")
        val hasPm = matched.contains("বিকাল") || matched.contains("বিকেল") || matched.contains("সন্ধ্যা") ||
            matched.contains("সন্ধে") || matched.contains("afternoon") || matched.contains("evening")
        val hasNight = matched.contains("রাত") || matched.contains("night")
        when {
            hasAm -> if (h == 12) h = 0
            hasNoon -> if (h in 1..11) h += 12
            hasPm -> if (h in 1..11) h += 12
            hasNight -> if (h in 1..11) h += 12 else if (h == 12) h = 0
            // No period word: "৩টায়" / "৮টা" -> 1..6 is afternoon/evening, 7..11 is morning.
            else -> if (h in 1..6) h += 12
        }
        if (h !in 0..23) return null
        return ClockTime(h, minute, matched)
    }

    /** Parses a spoken schedule phrase into a command plus the next trigger time. */
    fun parse(raw: String, nowMs: Long): ParsedSchedule? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val s = OfflineCommandParser.normalize(trimmed)
        if (s.isEmpty()) return null

        val rel = parseRelative(s)
        if (rel != null) {
            val rest = cleanCommand(s.replaceFirst(rel.matched, " "))
            if (rest.isEmpty()) return null
            return ParsedSchedule(
                command = rest,
                triggerAtMs = nowMs + rel.ms,
                repeatDaily = false,
                hour = -1,
                minute = -1,
                labelBn = rel.labelBn,
                labelEn = rel.labelEn,
                reminder = isReminderCommand(rest),
            )
        }

        val dailyMatch = dailyRe.find(s)
        val repeatDaily = dailyMatch != null
        val withoutPrefix = if (dailyMatch != null) s.substring(dailyMatch.value.length) else s
        val clock = parseClock(withoutPrefix) ?: return null
        val rest = cleanCommand(withoutPrefix.replaceFirst(clock.matched, " "))
        if (rest.isEmpty()) return null
        val trigger = nextDailyMs(clock.hour, clock.minute, nowMs)
        val bnTime = formatBengaliTime(clock.hour, clock.minute)
        val enTime = formatEnglishTime(clock.hour, clock.minute)
        return ParsedSchedule(
            command = rest,
            triggerAtMs = trigger,
            repeatDaily = repeatDaily,
            hour = clock.hour,
            minute = clock.minute,
            labelBn = if (repeatDaily) "প্রতিদিন $bnTime" else bnTime,
            labelEn = if (repeatDaily) "Every day $enTime" else enTime,
            reminder = isReminderCommand(rest),
        )
    }

    private fun parseRelative(s: String): Relative? {
        val bn = relBnRe.find(s)
        if (bn != null) {
            val n = bn.groupValues[1].toIntOrNull() ?: return null
            if (n <= 0) return null
            val unit = bn.groupValues[2]
            val mult = when {
                unit.startsWith("ঘ") -> 3600
                unit.startsWith("সে") -> 1
                else -> 60
            }
            val unitBn = when (mult) { 3600 -> "ঘণ্টা"; 1 -> "সেকেন্ড"; else -> "মিনিট" }
            val unitEn = when (mult) { 3600 -> if (n == 1) "hour" else "hours"; 1 -> if (n == 1) "second" else "seconds"; else -> if (n == 1) "minute" else "minutes" }
            return Relative(
                ms = n.toLong() * mult * 1000L,
                matched = bn.value,
                labelBn = "${OfflineCommandParser.toBengaliDigits(n.toString())} $unitBn পরে",
                labelEn = "$n $unitEn later",
            )
        }
        for (re in listOf(relEnRe, relEnRe2)) {
            val m = re.find(s) ?: continue
            val n = m.groupValues[1].toIntOrNull() ?: return null
            if (n <= 0) return null
            val unit = m.groupValues[2]
            val mult = when {
                unit.startsWith("h") -> 3600
                unit.startsWith("s") -> 1
                else -> 60
            }
            val unitBn = when (mult) { 3600 -> "ঘণ্টা"; 1 -> "সেকেন্ড"; else -> "মিনিট" }
            val unitEn = when (mult) { 3600 -> if (n == 1) "hour" else "hours"; 1 -> if (n == 1) "second" else "seconds"; else -> if (n == 1) "minute" else "minutes" }
            return Relative(
                ms = n.toLong() * mult * 1000L,
                matched = m.value,
                labelBn = "${OfflineCommandParser.toBengaliDigits(n.toString())} $unitBn পরে",
                labelEn = "$n $unitEn later",
            )
        }
        return null
    }

    private fun cleanCommand(s: String): String {
        var c = s.replace(Regex("\\s+"), " ").trim()
        c = c.trim(',', '.', ':', ';', '-', '।', ' ')
        c = c.replace(Regex("^(পরে|পর|after|in)\\s+"), "").trim()
        c = c.replace(Regex("^(মিনিটে|মিনিট|টায়|টার|টে|টা|minutes?|mins?|oclock|o'clock)\\s+"), "").trim()
        return c
    }

    /** Next time the clock shows [hour]:[minute] (today if still ahead, else tomorrow). */
    fun nextDailyMs(hour: Int, minute: Int, nowMs: Long): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = nowMs
        c.set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        c.set(Calendar.MINUTE, minute.coerceIn(0, 59))
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        if (c.timeInMillis <= nowMs) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    fun formatBengaliTime(hour: Int, minute: Int): String {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val period = when (h) {
            in 4..5 -> "ভোর"
            in 6..11 -> "সকাল"
            12 -> "দুপুর"
            in 13..16 -> "বিকাল"
            in 17..18 -> "সন্ধ্যা"
            else -> "রাত"
        }
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        val hBn = OfflineCommandParser.toBengaliDigits(h12.toString())
        return if (m == 0) "$period ${hBn}টা" else "$period $hBn:${OfflineCommandParser.toBengaliDigits(m.toString().padStart(2, '0'))}"
    }

    fun formatEnglishTime(hour: Int, minute: Int): String {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val am = h < 12
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return "$h12:${m.toString().padStart(2, '0')} ${if (am) "AM" else "PM"}"
    }
}

/** JSON helpers for saved schedule tasks. */
object ScheduleCodec {
    fun toJson(tasks: List<ScheduleTask>): String {
        val arr = JSONArray()
        for (t in tasks) {
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("command", t.command)
                    .put("labelBn", t.labelBn)
                    .put("labelEn", t.labelEn)
                    .put("triggerAtMs", t.triggerAtMs)
                    .put("repeatDaily", t.repeatDaily)
                    .put("hour", t.hour)
                    .put("minute", t.minute)
                    .put("enabled", t.enabled)
                    .put("reminder", t.reminder)
                    .put("createdAtMs", t.createdAtMs)
                    .put("lastFiredAtMs", t.lastFiredAtMs)
            )
        }
        return arr.toString()
    }

    fun fromJson(raw: String?): List<ScheduleTask> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<ScheduleTask>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val command = o.optString("command", "").trim()
                if (command.isEmpty()) continue
                out.add(
                    ScheduleTask(
                        id = o.optString("id", "t$i"),
                        command = command,
                        labelBn = o.optString("labelBn", ""),
                        labelEn = o.optString("labelEn", ""),
                        triggerAtMs = o.optLong("triggerAtMs", 0L),
                        repeatDaily = o.optBoolean("repeatDaily", false),
                        hour = o.optInt("hour", -1),
                        minute = o.optInt("minute", -1),
                        enabled = o.optBoolean("enabled", true),
                        reminder = o.optBoolean("reminder", false),
                        createdAtMs = o.optLong("createdAtMs", 0L),
                        lastFiredAtMs = o.optLong("lastFiredAtMs", 0L),
                    )
                )
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }
}

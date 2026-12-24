package com.irfan.sokha.assistant

/** Commands that work without any API key or internet (Android SpeechRecognizer + TTS). */
sealed interface OfflineCommand {
    data class OpenApp(val query: String, val packageName: String?) : OfflineCommand
    data class TapText(val text: String) : OfflineCommand
    data class TypeText(val text: String) : OfflineCommand
    data class Scroll(val direction: String) : OfflineCommand // up | down
    data object Back : OfflineCommand
    data object Home : OfflineCommand
    data object ReadScreen : OfflineCommand
    data object Time : OfflineCommand
    data object Date : OfflineCommand
    data object TimeAndDate : OfflineCommand
    data class Flashlight(val on: Boolean) : OfflineCommand
    data class Volume(val direction: String) : OfflineCommand // up | down | mute | unmute
    data class Call(val target: String) : OfflineCommand
    data class WhatsApp(val target: String, val message: String?) : OfflineCommand
    data class SetAlarm(val hour: Int, val minute: Int) : OfflineCommand
    data class SetTimer(val seconds: Int) : OfflineCommand
    data object Stop : OfflineCommand
    data class ExpenseAdd(val amount: Int, val category: String, val note: String = "") : OfflineCommand
    data object ExpenseToday : OfflineCommand
    data object ExpenseMonth : OfflineCommand
    data object ExpenseDeleteLast : OfflineCommand
    data class NoteAdd(val text: String, val tag: String = "") : OfflineCommand
    data object NoteList : OfflineCommand
    data class NoteSearch(val query: String) : OfflineCommand
    data object NoteDeleteLast : OfflineCommand
    data object BatteryStatus : OfflineCommand
    data object CleanupScan : OfflineCommand
    data object CleanupRun : OfflineCommand
    data object BriefingOn : OfflineCommand
    data object BriefingOff : OfflineCommand
    data class BriefingTime(val hour: Int, val minute: Int) : OfflineCommand
    data object Unknown : OfflineCommand
}

/**
 * Rule based parser for Bengali and English voice commands.
 * It runs before any network call, so common phone control is free and instant.
 */
object OfflineCommandParser {
    private val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun normalize(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (c in raw.trim().lowercase()) {
            sb.append(
                when (c) {
                    in '০'..'৯' -> ('0' + (c - '০'))
                    '’', '‘' -> '\''
                    else -> c
                }
            )
        }
        var s = sb.toString()
        s = s.replace(Regex("[\\u0964?!,.;\\\"“”]"), " ")
        s = s.replace(Regex("\\s+"), " ").trim()
        return s
    }

    fun toWesternDigits(raw: String): String = buildString {
        for (c in raw) append(if (c in '০'..'৯') ('0' + (c - '০')) else c)
    }

    fun toBengaliDigits(raw: String): String = buildString {
        for (c in raw) append(if (c in '0'..'9') bnDigits[c - '0'] else c)
    }

    private fun hasAny(s: String, vararg words: String): Boolean = words.any { s.contains(it) }

    fun parse(raw: String): OfflineCommand {
        var s = normalize(raw)
        if (s.isEmpty()) return OfflineCommand.Unknown
        // keep ':' only for clock times like 9:30; drop it elsewhere
        s = if (Regex("\\d{1,2}:\\d{2}").containsMatchIn(s)) s.replace(":", " : ").replace(Regex("\\s+"), " ").replace(" : ", ":") else s.replace(":", " ")

        // 1. stop
        if (s == "থামো" || s == "থাম" || s == "বন্ধ" || s == "বন্ধ করো" || s == "স্টপ" || s == "stop" || s == "stop listening" ||
            s == "quit" || s == "exit" || s == "শেষ করো" || s == "সেশন বন্ধ করো" || s == "বন্ধ হয়ে যাও"
        ) return OfflineCommand.Stop
        if (hasAny(s, "সেশন বন্ধ", "stop listening", "end session")) return OfflineCommand.Stop

        // 2. time / date
        val timeWords = hasAny(s, "কয়টা বাজে", "কয়টা বাজল", "কটা বাজে", "কটা বাজল", "সময় কত", "সময় বল", "কয়টা সময়", "what time", "what's the time", "whats the time", "time please", "current time", "tell me the time", "টাইম কত", "সময় জানাও", "এখন সময়")
        val dateWords = hasAny(s, "তারিখ", "আজ কী দিন", "আজ কি দিন", "আজ কোন দিন", "what date", "what's the date", "whats the date", "today's date", "todays date", "what day is", "what's today", "আজকের দিন", "আজ কী বার", "আজ কি বার")
        if (timeWords && dateWords) return OfflineCommand.TimeAndDate
        if (timeWords) return OfflineCommand.Time
        if (dateWords) return if (hasAny(s, "তারিখ", "date")) OfflineCommand.Date else OfflineCommand.TimeAndDate

        // 3. flashlight / torch
        val flashHint = hasAny(s, "টর্চ", "ফ্ল্যাশলাইট", "ফ্ল্যাশ লাইট", "লাইট", "torch", "flashlight", "flash light")
        if (flashHint) {
            if (hasAny(s, "নেভাও", "নিভাও", "বন্ধ", "অফ", "off", "turn off")) return OfflineCommand.Flashlight(false)
            if (hasAny(s, "জ্বালাও", "চালু", "অন", "on", "turn on")) return OfflineCommand.Flashlight(true)
        }

        // 4. volume
        if (hasAny(s, "ভলিউম", "শব্দ", "সাউন্ড", "volume", "sound", "mute", "আনমিউট", "unmute", "লাউড", "louder", "quieter")) {
            if (hasAny(s, "আনমিউট", "unmute")) return OfflineCommand.Volume("unmute")
            if (hasAny(s, "মিউট", "mute", "সাউন্ড বন্ধ", "শব্দ বন্ধ", "silence")) return OfflineCommand.Volume("mute")
            if (hasAny(s, "বাড়াও", "বাড়া", "up", "increase", "louder", "বেশি")) return OfflineCommand.Volume("up")
            if (hasAny(s, "কমাও", "কম", "down", "decrease", "quieter", "কমিয়ে")) return OfflineCommand.Volume("down")
        }

        // 5. alarm
        if (hasAny(s, "অ্যালার্ম", "এলার্ম", "alarm")) {
            val alarm = parseAlarm(s)
            if (alarm != null) return alarm
        }

        // 6. timer
        if (hasAny(s, "টাইমার", "timer")) {
            val secs = parseDurationSeconds(s)
            if (secs != null && secs > 0) return OfflineCommand.SetTimer(secs)
        }

        // 7. whatsapp
        if (hasAny(s, "হোয়াটসঅ্যাপ", "হোয়াটসআপ", "হোয়াটস এপ", "হোয়াটসএপ", "whatsapp", "whats app")) {
            val wa = parseWhatsApp(s)
            if (wa != null) return wa
        }

        // 8. call
        val call = parseCall(s)
        if (call != null) return call

        // 9. back / home
        if (s == "ব্যাক" || s == "back" || s == "go back" || hasAny(s, "পিছনে যাও", "পেছেনে যাও", "পেছনে যাও", "পিছিয়ে যাও", "ব্যাক করো", "ব্যাক দাও", "go back", "press back")) {
            return OfflineCommand.Back
        }
        if (s == "হোম" || s == "home" || s == "go home" || s == "home screen" || hasAny(s, "হোমে যাও", "হোম স্ক্রিন", "মূল স্ক্রিন", "মেইন স্ক্রিন", "মূল পর্দা")) {
            return OfflineCommand.Home
        }

        // 10. scroll
        if (hasAny(s, "স্ক্রল", "scroll")) {
            if (hasAny(s, "নিচে", "down", "নিম্নে")) return OfflineCommand.Scroll("down")
            if (hasAny(s, "উপরে", "up", "ওপরে")) return OfflineCommand.Scroll("up")
            if (s == "স্ক্রল করো" || s == "স্ক্রল" || s == "scroll") return OfflineCommand.Scroll("down")
        }
        if (s == "নিচে যাও" || s == "নিচে নামো" || s == "go down") return OfflineCommand.Scroll("down")
        if (s == "উপরে যাও" || s == "উপরে উঠো" || s == "go up") return OfflineCommand.Scroll("up")

        // 11. read screen
        if (hasAny(s, "স্ক্রিন পড়", "স্ক্রিনে কী", "স্ক্রিনে কি", "কী দেখছ", "কি দেখছ", "পড়ে শোনাও", "পড়ে বল", "read screen", "read the screen", "what's on screen", "what is on the screen", "what's on the screen", "read this screen", "screen read", "পর্দা পড়", "পড়ো")) {
            return OfflineCommand.ReadScreen
        }

        // 12. tap text
        val tap = parseTap(s)
        if (tap != null) return tap

        // 13. type text
        val type = parseType(s)
        if (type != null) return type

        // 14. open app
        val open = parseOpenApp(s)
        if (open != null) return open

        // 15. expense
        if (hasAny(s, "খরচ", "expense")) {
            if (hasAny(s, "মুছ", "delete")) return OfflineCommand.ExpenseDeleteLast
            if (hasAny(s, "আজ")) return OfflineCommand.ExpenseToday
            if (hasAny(s, "মাস", "month")) return OfflineCommand.ExpenseMonth
            if (hasAny(s, "দেখাও", "show", "তালিকা", "list")) {
                if (hasAny(s, "আজ")) return OfflineCommand.ExpenseToday
                return OfflineCommand.ExpenseMonth
            }
            val amountMatch = Regex("(\\d+)").find(s)
            if (amountMatch != null) {
                val amount = amountMatch.groupValues[1].toIntOrNull() ?: 0
                val category = com.irfan.sokha.expense.ExpensePolicy.parseCategory(s)
                var note = s.replace(Regex("\\d+"), "").trim()
                for (c in com.irfan.sokha.expense.ExpensePolicy.CATEGORIES) note = note.replace(c, "", ignoreCase = true)
                note = note.replace(Regex("(টাকা|খরচ|যোগ\\s*করো|যোগ\\s*কর|add|expense)", RegexOption.IGNORE_CASE), "").trim()
                return OfflineCommand.ExpenseAdd(amount, category, note)
            }
        }

        // 16. notes
        if (hasAny(s, "নোট", "note")) {
            if (hasAny(s, "খোঁজ", "search", "find")) {
                val q = s.substringAfter("খোঁজ").substringAfter("search").substringAfter("find").trim()
                return OfflineCommand.NoteSearch(q.ifBlank { s })
            }
            if (hasAny(s, "মুছ", "delete")) return OfflineCommand.NoteDeleteLast
            if (hasAny(s, "দেখাও", "show", "তালিকা", "list")) return OfflineCommand.NoteList
            var text = s
            for (lead in listOf("নোট লেখো", "নোট লিখো", "নোট লেখ", "note add", "add note", "note")) {
                val i = text.indexOf(lead)
                if (i >= 0) { text = text.substring(i + lead.length).trim(); break }
            }
            if (text.isNotBlank() && text != s) return OfflineCommand.NoteAdd(text)
            if (s.startsWith("note ")) return OfflineCommand.NoteAdd(s.removePrefix("note ").trim())
        }

        // 17. battery
        if (hasAny(s, "ব্যাটারি", "battery")) return OfflineCommand.BatteryStatus

        // 18. cleanup
        if (hasAny(s, "ক্লিন", "cleanup", "clean", "পরিষ্কার")) {
            if (hasAny(s, "চালাও", "করো", "কর", "delete", "মুছ", "now")) return OfflineCommand.CleanupRun
            return OfflineCommand.CleanupScan
        }

        // 19. briefing
        if (hasAny(s, "ব্রিফিং", "briefing")) {
            if (hasAny(s, "বন্ধ", "off", "disable")) return OfflineCommand.BriefingOff
            val m = Regex("(\\d+)").find(s)
            if (m != null && hasAny(s, "সময়", "time", "টা")) {
                val h = (m.groupValues[1].toIntOrNull() ?: 0)
                val hour = if (h in 1..7 && hasAny(s, "বিকাল", "সন্ধ্যা", "রাত", "pm")) h + 12 else h
                return OfflineCommand.BriefingTime(hour.coerceIn(0, 23), 0)
            }
            return OfflineCommand.BriefingOn
        }

        return OfflineCommand.Unknown
    }

    private fun parseOpenApp(s: String): OfflineCommand.OpenApp? {
        var target: String? = null
        for (suf in listOf("খুলে দাও", "খুলে দে", "খুলো", "খোলো", "চালু করো", "চালু কর", "ওপেন করো", "ওপেন কর", "open করো", "open কর")) {
            if (s.endsWith(" " + suf) || s == suf) {
                target = s.removeSuffix(suf).removeSuffix(" ").trim()
                if (target.endsWith(" কে") || target.endsWith(" টা") || target.endsWith(" টি")) target = target.dropLast(2).trim()
                break
            }
        }
        if (target == null && s.startsWith("open ")) target = s.removePrefix("open ").trim()
        if (target == null && s.startsWith("launch ")) target = s.removePrefix("launch ").trim()
        if (target == null && s.startsWith("start ")) target = s.removePrefix("start ").trim()
        if (target == null) return null
        target = target.removePrefix("the ").removeSuffix(" app").removeSuffix(" অ্যাপ").trim()
        if (target.isEmpty()) return null
        // "গুগলে সার্চ করো" or "ফোন করো" is not an app open
        if (target.contains("সার্চ") || target.contains("search")) return null
        return OfflineCommand.OpenApp(target, AppCatalog.packageFor(target))
    }

    private val tapBans = listOf("কল", "ফোন", "call", "phone", "whatsapp", "হোয়াটস", "alarm", "অ্যালার্ম", "timer", "টাইমার")

    private fun parseTap(s: String): OfflineCommand.TapText? {
        // "X এ ক্লিক করো", "X এ ট্যাপ করো", "X এ চাপ দাও", "X চাপো", "X ক্লিক করো"
        val bnPatterns = listOf(
            Regex("^(.+?)\\s+এ\\s+(?:ক্লিক|ট্যাপ|টাচ|চাপ)\\s*(?:করো|কর|দাও|দে)?$"),
            Regex("^(.+?)\\s+(?:ক্লিক|ট্যাপ)\\s*(?:করো|কর|দাও|দে)$"),
            Regex("^(.+?)\\s+(?:চাপো|চাপ দাও|চেপে দাও)$"),
            Regex("^(?:ক্লিক|ট্যাপ|চাপ)\\s*(?:করো|কর)\\s+(.+)$"),
        )
        for (r in bnPatterns) {
            val m = r.find(s) ?: continue
            val t = cleanTarget(m.groupValues[1])
            if (t.isNotBlank() && tapBans.none { t == it }) return OfflineCommand.TapText(t)
        }
        // English: "tap Settings", "click on the Settings button", "press OK"
        val en = Regex("^(?:tap|click|press|select|touch)\\s+(?:on\\s+)?(.+)$").find(s)
        if (en != null) {
            var t = en.groupValues[1].trim()
            t = t.removePrefix("the ").trim()
            t = t.removeSuffix(" button").removeSuffix(" option").removeSuffix(" tab").removeSuffix(" বাটন").trim()
            t = cleanTarget(t)
            if (t.isNotBlank() && tapBans.none { t == it }) return OfflineCommand.TapText(t)
        }
        // Bengali: "X বাটনে ক্লিক করো" / "X বাটনে চাপ দাও"
        val bn2 = Regex("^(.+?)\\s+(?:বাটনে|অপশনে|ট্যাবে|লেখায়)\\s+(?:ক্লিক|ট্যাপ|চাপ)\\s*(?:করো|কর|দাও|দে)?$").find(s)
        if (bn2 != null) {
            val t = cleanTarget(bn2.groupValues[1])
            if (t.isNotBlank()) return OfflineCommand.TapText(t)
        }
        return null
    }

    private fun cleanTarget(raw: String): String =
        raw.trim().removeSuffix(" এ").removeSuffix(" এ।").trim()

    private fun parseType(s: String): OfflineCommand.TypeText? {
        val bn = Regex("^(?:লেখো|টাইপ করো|টাইপ কর|লিখো|লিখে দাও)\\s+(.+)$").find(s)
        if (bn != null) return OfflineCommand.TypeText(bn.groupValues[1].trim())
        val en = Regex("^(?:type|write|enter)\\s+(.+)$").find(s)
        if (en != null) return OfflineCommand.TypeText(en.groupValues[1].trim())
        return null
    }

    private fun parseCall(s: String): OfflineCommand.Call? {
        // English: "call Maa", "phone 017...", "dial Maa"
        val en = Regex("^(?:call|phone|dial)\\s+(.+)$").find(s)
        if (en != null) {
            var t = en.groupValues[1].trim()
            t = t.replace(Regex("\\s+(please|now)$"), "").trim()
            t = t.removeSuffix(" কে").trim()
            if (t.isNotBlank() && !t.contains("whatsapp") && !t.contains("হোয়াটস")) return OfflineCommand.Call(t)
        }
        // Bengali: "মা কে কল করো", "মাকে ফোন করো", "017... নাম্বারে কল দাও"
        val bn = Regex("^(.+?)\\s*(?:কে)?\\s*(?:ফোন|কল|ফোনে)\\s*(?:করো|কর|দাও|দে|দিন|করো তো)$").find(s)
        if (bn != null) {
            var t = bn.groupValues[1].trim().removeSuffix(" কে").removeSuffix("কে").trim()
            t = t.replace(Regex("^(নম্বরে|নাম্বার|নাম্বারে)\\s+"), "").trim()
            if (t.isNotBlank() && !t.contains("whatsapp") && !t.contains("হোয়াটস")) return OfflineCommand.Call(t)
        }
        // "X কে কল" without verb
        val bn2 = Regex("^(.+?)\\s+কে\\s+(?:ফোন|কল)$").find(s)
        if (bn2 != null) {
            val t = bn2.groupValues[1].trim()
            if (t.isNotBlank()) return OfflineCommand.Call(t)
        }
        return null
    }

    private fun parseWhatsApp(s: String): OfflineCommand.WhatsApp? {
        // "X কে হোয়াটসঅ্যাপে মেসেজ পাঠাও Y" / "X কে হোয়াটসঅ্যাপ করো Y লিখে"
        var rest = s
        for (k in listOf("হোয়াটসঅ্যাপে", "হোয়াটসঅ্যাপ", "হোয়াটসআপে", "হোয়াটসআপ", "হোয়াটস এপ", "হোয়াটসএপ", "whatsapp", "whats app")) {
            val i = rest.indexOf(k)
            if (i >= 0) {
                rest = (rest.substring(0, i) + " " + rest.substring(i + k.length)).trim()
                break
            }
        }
        // split off the message part
        var msg: String? = null
        val msgMarkers = listOf(
            "মেসেজ পাঠিয়ে দাও", "মেসেজ পাঠাও", "মেসেজ লেখো", "মেসেজ লিখে দাও", "মেসেজ দাও", "মেসেজ বলো", "মেসেজ করো",
            "মেসেজ", "message saying", "message", "লিখে পাঠাও", "লিখে দাও", "লেখো", "বলো", "saying", "text"
        )
        for (m in msgMarkers) {
            val i = rest.indexOf(m)
            if (i > 0) {
                msg = rest.substring(i + m.length).trim()
                rest = rest.substring(0, i).trim()
                break
            }
        }
        var target = rest.replace(Regex("^(একটা|একটি)\\s+"), "").trim()
        target = target.removeSuffix(" কে").removeSuffix("কে").trim()
        if (target.startsWith("করো ") || target.startsWith("কর ")) target = target.substringAfter(" ").trim()
        target = target.removePrefix("to ").trim()
        val rawMsg = msg
        if (rawMsg != null) {
            var m = rawMsg.removeSuffix(" পাঠাও").removeSuffix(" পাঠিয়ে দাও").removeSuffix(" send").removeSuffix(" দাও").trim()
            for (lead in listOf("যে ", "লেখো ", "বলো ", "দিয়ে ", "that ", "করে ")) {
                if (m.startsWith(lead)) m = m.removePrefix(lead).trim()
            }
            msg = m.ifBlank { null }
        }
        if (target.isBlank()) return null
        return OfflineCommand.WhatsApp(target, msg)
    }

    private fun parseAlarm(s: String): OfflineCommand.SetAlarm? {
        val m = Regex("(\\d{1,2})(?::(\\d{2}))?").find(s) ?: return null
        var hour = m.groupValues[1].toIntOrNull() ?: return null
        val minute = m.groupValues[2].toIntOrNull() ?: 0
        if (minute !in 0..59) return null
        val isPm = hasAny(s, "দুপুর", "বিকাল", "বিকেল", "সন্ধ্যা", "রাত", "রাতে", "pm", "evening", "night", "afternoon")
        val isAm = hasAny(s, "সকাল", "ভোর", "am", "morning")
        val hasColon = m.groupValues[2].isNotEmpty()
        if (isPm) {
            if (hour in 1..11) hour += 12
            else if (hour == 12 && hasAny(s, "রাত", "রাতে", "night")) hour = 0
        } else if (isAm && hour == 12) {
            hour = 0
        } else if (!hasColon && !isAm && !isPm && hour in 1..7) {
            // "৭টার অ্যালার্ম" without a period: keep as given
        }
        if (hour !in 0..23) return null
        return OfflineCommand.SetAlarm(hour, minute)
    }

    fun parseDurationSeconds(s: String): Int? {
        var total = 0
        var found = false
        val re = Regex("(\\d+)\\s*(ঘণ্টা|ঘন্টা|hour|hours|hr|hrs|মিনিট|minute|minutes|min|mins|সেকেন্ড|second|seconds|sec|secs)")
        for (m in re.findAll(s)) {
            val n = m.groupValues[1].toIntOrNull() ?: continue
            val unit = m.groupValues[2]
            val mult = when {
                unit.startsWith("ঘ") || unit.startsWith("hour") || unit.startsWith("hr") -> 3600
                unit.startsWith("মি") || unit.startsWith("min") -> 60
                else -> 1
            }
            total += n * mult
            found = true
        }
        return if (found) total else null
    }
}

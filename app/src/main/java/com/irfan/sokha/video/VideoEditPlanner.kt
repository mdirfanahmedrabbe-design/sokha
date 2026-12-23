package com.irfan.sokha.video

object VideoEditPlanner {

    private val bnDigits = mapOf('০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4', '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9')

    private fun normalizeDigits(s: String): String = s.map { bnDigits[it] ?: it }.joinToString("")

    private fun timesMs(text: String): List<Long> {
        val norm = normalizeDigits(text)
        val regex = Regex("(\\d+(?:\\.\\d+)?)\\s*(সেকেন্ড|sec|secs|s|মিনিট|min|mins|m)\\b", RegexOption.IGNORE_CASE)
        return regex.findAll(norm).map { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: 0.0
            val unit = m.groupValues[2].lowercase()
            val ms = if (unit.startsWith("মিন") || unit.startsWith("min") || unit == "m") v * 60000 else v * 1000
            ms.toLong()
        }.toList()
    }

    private fun hasAny(text: String, vararg keys: String): Boolean {
        val s = text.lowercase()
        return keys.any { s.contains(it.lowercase()) }
    }

    fun plan(text: String, durationMs: Long = 0L): VideoEditPlan? {
        val s = text.trim()
        if (s.isEmpty()) return null
        val lower = s.lowercase()
        val isVideo = lower.contains("ভিডিও") || lower.contains("video")
        val isEdit = hasAny(s, "এডিট", "edit", "কাটো", "কাট", "কেটে", "trim", "cut", "মিউট", "mute", "silent", "শব্দ বন্ধ", "স্পিড", "speed", "ঘোরাও", "rotate",
            "ক্রপ", "crop", "9:16", "1:1", "16:9", "সাবটাইটেল", "subtitle", "ভয়েসওভার", "voiceover", "অডিও বের", "extract", "audio out", "কম্প্রেস", "compress",
            "whatsapp", "হোয়াটসঅ্যাপ", "ছোট", "ফেড", "fade", "জোড়া", "join", "মার্জ", "merge", "ব্যাকগ্রাউন্ড", "bgm", "music", "মিউজিক")
        if (!isEdit && !isVideo) return null
        if ((lower.contains("ভিডিও এডিট") || lower.contains("video edit")) &&
            !hasAny(s, "কাট", "trim", "cut", "mute", "মিউট", "speed", "স্পিড", "rotate", "ঘোরাও", "crop", "ক্রপ", "subtitle", "সাবটাইটেল",
                "voiceover", "ভয়েসওভার", "extract", "অডিও বের", "compress", "কম্প্রেস", "whatsapp", "fade", "ফেড", "join", "জোড়া", "bgm", "music", "মিউজিক", "ব্যাকগ্রাউন্ড")) {
            return VideoEditPlan(
                ops = emptyList(),
                summary = "ভিডিও এডিট",
                question = "কী করতে চান? (ট্রিম/মিউট/স্পিড/ক্রপ/সাবটাইটেল/ভয়েসওভার/অডিও বের/কম্প্রেস/ফেড/জোড়া)",
                defaultAnswer = "ট্রিম",
            )
        }

        val ops = mutableListOf<EditOp>()
        val times = timesMs(s)
        val summaryParts = mutableListOf<String>()

        if (hasAny(s, "শুরুটা কেটে", "শুরু কেটে", "start cut", "trim start", "প্রথম")) {
            val cut = if (times.isNotEmpty()) times[0] else 3000L
            val end = if (durationMs > 0) durationMs else Long.MAX_VALUE
            ops.add(EditOp.Trim(cut, end))
            summaryParts.add("শুরু ${cut / 1000}s কাটা")
        } else if (hasAny(s, "শেষটা কেটে", "শেষ কেটে", "end cut", "trim end")) {
            val cut = if (times.isNotEmpty()) times[0] else 3000L
            val end = if (durationMs > 0) (durationMs - cut).coerceAtLeast(1000) else Long.MAX_VALUE
            ops.add(EditOp.Trim(0, end))
            summaryParts.add("শেষ ${cut / 1000}s কাটা")
        } else if (hasAny(s, "কাটো", "কাট", "কেটে", "trim", "cut")) {
            if (times.size >= 2) {
                ops.add(EditOp.Trim(times[0], times[1]))
                summaryParts.add("ট্রিম ${times[0] / 1000}s–${times[1] / 1000}s")
            } else if (times.size == 1) {
                ops.add(EditOp.Trim(0, times[0]))
                summaryParts.add("প্রথম ${times[0] / 1000}s রাখা")
            } else {
                return VideoEditPlan(
                    ops = emptyList(),
                    summary = "ট্রিম",
                    question = "কত সেকেন্ড থেকে কত সেকেন্ড রাখব? (যেমন: ৫ থেকে ৩০ সেকেন্ড)",
                    defaultAnswer = "০ থেকে ৩০ সেকেন্ড",
                )
            }
        }

        if (hasAny(s, "মাঝখান", "middle", "অংশ কেটে")) {
            if (times.size >= 2) {
                ops.add(EditOp.Cut(times[0], times[1]))
                summaryParts.add("মাঝখান ${times[0] / 1000}s–${times[1] / 1000}s কাটা")
            }
        }

        if (hasAny(s, "মিউট", "mute", "silent", "শব্দ বন্ধ")) {
            ops.add(EditOp.Mute)
            summaryParts.add("অডিও মিউট")
        }
        if (hasAny(s, "ব্যাকগ্রাউন্ড", "bgm", "background", "মিউজিক", "music")) {
            val vol = if (s.contains("কম")) 0.2f else 0.35f
            ops.add(EditOp.AddMusic(vol))
            summaryParts.add("ব্যাকগ্রাউন্ড মিউজিক")
        }
        if (hasAny(s, "অডিও বদল", "replace audio")) {
            ops.add(EditOp.ReplaceAudio())
            summaryParts.add("অডিও বদল")
        }
        if (hasAny(s, "স্পিড বাড়াও", "speed up", "2x", "দ্বিগুণ")) {
            ops.add(EditOp.Speed(2f))
            summaryParts.add("২x স্পিড")
        } else if (hasAny(s, "স্লো", "slow", "0.5", "slow down", "ধীর")) {
            ops.add(EditOp.Speed(0.5f))
            summaryParts.add("০.৫x স্পিড")
        }
        if (hasAny(s, "ঘোরাও", "rotate", "ঘুরাও")) {
            val deg = if (s.contains("180")) 180 else if (s.contains("270")) 270 else 90
            ops.add(EditOp.Rotate(deg))
            summaryParts.add("${deg}° রোটেট")
        }
        VideoAspects.parse(s)?.let { asp ->
            ops.add(EditOp.Crop(asp))
            summaryParts.add("ক্রপ $asp")
        }
        if (hasAny(s, "সাবটাইটেল", "subtitle", "ক্যাপশন", "caption")) {
            val txt = extractAfter(s, listOf("সাবটাইটেল", "subtitle", "ক্যাপশন"))
            ops.add(EditOp.Subtitles(txt, burnIn = !s.contains("soft")))
            summaryParts.add("সাবটাইটেল")
        }
        if (hasAny(s, "ভয়েসওভার", "voiceover", "voice over")) {
            val txt = extractAfter(s, listOf("ভয়েসওভার", "voiceover", "voice over"))
            ops.add(EditOp.Voiceover(txt))
            summaryParts.add("ভয়েসওভার")
        }
        if (hasAny(s, "অডিও বের", "extract", "audio out")) {
            ops.add(EditOp.ExtractAudio)
            summaryParts.add("অডিও বের")
        }
        if (hasAny(s, "কম্প্রেস", "compress", "ছোট", "whatsapp", "হোয়াটসঅ্যাপ")) {
            ops.add(EditOp.Compress())
            summaryParts.add("কম্প্রেস (WhatsApp)")
        }
        if (hasAny(s, "ফেড", "fade")) {
            ops.add(EditOp.Fade())
            summaryParts.add("ফেড ইন/আউট")
        }
        if (hasAny(s, "জোড়া", "join", "মার্জ", "merge", "একসাথে")) {
            ops.add(EditOp.Join)
            summaryParts.add("ক্লিপ জোড়া")
        }

        if (ops.isEmpty()) return null
        return VideoEditPlan(
            ops = ops,
            summary = summaryParts.joinToString(", ").ifBlank { "ভিডিও এডিট" },
        )
    }

    private fun extractAfter(s: String, keys: List<String>): String {
        for (k in keys) {
            val idx = s.lowercase().indexOf(k.lowercase())
            if (idx >= 0) {
                val rest = s.substring(idx + k.length).trim(' ', ':', '：', '-', '–')
                if (rest.isNotBlank()) return rest
            }
        }
        return ""
    }
}
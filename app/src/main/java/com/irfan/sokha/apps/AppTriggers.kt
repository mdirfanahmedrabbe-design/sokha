package com.irfan.sokha.apps

import com.irfan.sokha.assistant.OfflineCommandParser
import org.json.JSONArray
import org.json.JSONObject

/** A user-added app with its own voice trigger, e.g. trigger "স্টুডিও" -> Toonova, plus optional steps. */
data class CustomApp(
    val id: String,
    val trigger: String,
    val packageName: String,
    val appLabel: String,
    val steps: List<String> = emptyList(),
    val createdAtMs: Long = 0L,
)

/** Ready-made social app templates for the "অ্যাপ" screen. */
data class AppTemplate(
    val id: String,
    val trigger: String,
    val packageName: String,
    val appLabel: String,
    val titleBn: String,
    val titleEn: String,
    val steps: List<String> = emptyList(),
)

/** One saved step that runs after the app opens. */
sealed interface PlannedStep {
    data class Tap(val text: String) : PlannedStep
    data class Type(val text: String) : PlannedStep
    data class Wait(val ms: Long) : PlannedStep
    data class Scroll(val direction: String) : PlannedStep
    data object Back : PlannedStep
    data object Home : PlannedStep
}

/**
 * Pure matching rules for custom app triggers and step parsing. No Android imports.
 * Step line format: "tap:Search", "type:গান", "wait:1500", "scroll:down", "back", "home".
 * A plain line without a prefix is a tap on that text.
 */
object AppTriggerPolicy {
    const val MAX_APPS = 60
    const val MAX_STEPS = 8
    const val MAX_STEP_CHARS = 120
    const val MAX_TRIGGER_CHARS = 40

    val TEMPLATES: List<AppTemplate> = listOf(
        AppTemplate("tpl_youtube", "ইউটিউব", "com.google.android.youtube", "YouTube", "ইউটিউব", "YouTube", listOf("wait:1500")),
        AppTemplate("tpl_facebook", "ফেসবুক", "com.facebook.katana", "Facebook", "ফেসবুক", "Facebook", listOf("wait:1500", "scroll:down")),
        AppTemplate("tpl_messenger", "মেসেঞ্জার", "com.facebook.orca", "Messenger", "মেসেঞ্জার", "Messenger", listOf("wait:1500")),
        AppTemplate("tpl_whatsapp", "হোয়াটসঅ্যাপ", "com.whatsapp", "WhatsApp", "হোয়াটসঅ্যাপ", "WhatsApp", listOf("wait:1500")),
        AppTemplate("tpl_instagram", "ইনস্টাগ্রাম", "com.instagram.android", "Instagram", "ইনস্টাগ্রাম", "Instagram", listOf("wait:1500", "scroll:down")),
        AppTemplate("tpl_tiktok", "টিকটক", "com.zhiliaoapp.musically", "TikTok", "টিকটক", "TikTok", listOf("wait:1500", "scroll:down")),
        AppTemplate("tpl_telegram", "টেলিগ্রাম", "org.telegram.messenger", "Telegram", "টেলিগ্রাম", "Telegram", listOf("wait:1500")),
        AppTemplate("tpl_x", "এক্স", "com.twitter.android", "X", "এক্স (টুইটার)", "X (Twitter)", listOf("wait:1500", "scroll:down")),
    )

    fun normalize(s: String): String = OfflineCommandParser.normalize(s)

    fun capTrigger(raw: String): String = raw.trim().replace(Regex("\\s+"), " ").take(MAX_TRIGGER_CHARS)

    fun capSteps(steps: List<String>): List<String> =
        steps.map { it.trim().take(MAX_STEP_CHARS) }.filter { it.isNotEmpty() }.take(MAX_STEPS)

    fun parseStep(raw: String): PlannedStep? {
        val line = raw.trim()
        if (line.isEmpty()) return null
        val idx = line.indexOf(':')
        if (idx <= 0) {
            return when (line.lowercase()) {
                "wait", "অপেক্ষা" -> PlannedStep.Wait(800)
                "back", "ব্যাক" -> PlannedStep.Back
                "home", "হোম" -> PlannedStep.Home
                "scroll" -> PlannedStep.Scroll("down")
                "scroll up" -> PlannedStep.Scroll("up")
                "scroll down" -> PlannedStep.Scroll("down")
                else -> PlannedStep.Tap(line)
            }
        }
        val head = line.substring(0, idx).trim().lowercase()
        val tail = line.substring(idx + 1).trim()
        return when (head) {
            "tap", "tap_text", "ট্যাপ" -> if (tail.isBlank()) null else PlannedStep.Tap(tail)
            "type", "type_text", "লেখো", "টাইপ" -> if (tail.isBlank()) null else PlannedStep.Type(tail)
            "wait", "অপেক্ষা" -> PlannedStep.Wait((tail.toLongOrNull() ?: 800L).coerceIn(100L, 10_000L))
            "scroll" -> PlannedStep.Scroll(if (tail.equals("up", true)) "up" else "down")
            "back", "ব্যাক" -> PlannedStep.Back
            "home", "হোম" -> PlannedStep.Home
            else -> PlannedStep.Tap(line)
        }
    }

    private val openPrefixes = listOf("open ", "launch ", "start ")
    private val openSuffixes = listOf("খুলে দাও", "খুলে দে", "খুলো", "খোলো", "চালু করো", "চালু কর", "চালাও", "ওপেন করো", "ওপেন কর")

    /**
     * Returns the custom app that matches this spoken command, or null.
     * Matches "স্টুডিও খোলো", "open স্টুডিও", "স্টুডিও চালাও" and the bare trigger "স্টুডিও".
     */
    fun matchOpen(rawText: String, apps: List<CustomApp>): CustomApp? {
        if (apps.isEmpty()) return null
        val s = normalize(rawText)
        if (s.isEmpty()) return null
        var candidate = s
        var hadOpenVerb = false
        for (p in openPrefixes) {
            if (candidate.startsWith(p)) {
                candidate = candidate.removePrefix(p).trim()
                hadOpenVerb = true
                break
            }
        }
        if (!hadOpenVerb) {
            for (suf in openSuffixes) {
                if (candidate == suf) {
                    candidate = ""
                    hadOpenVerb = true
                    break
                }
                if (candidate.endsWith(" " + suf)) {
                    candidate = candidate.removeSuffix(suf).trim()
                    hadOpenVerb = true
                    break
                }
            }
        }
        candidate = candidate.removePrefix("the ").removeSuffix(" app").removeSuffix(" অ্যাপ").trim()
        if (candidate.isEmpty()) return null
        val sorted = apps.filter { it.trigger.isNotBlank() }.sortedByDescending { normalize(it.trigger).length }
        for (a in sorted) {
            val t = normalize(a.trigger)
            if (t.isEmpty()) continue
            if (candidate == t) return a
            if (hadOpenVerb && (candidate.endsWith(" " + t) || candidate.startsWith("$t "))) return a
            if (hadOpenVerb && t.contains(candidate) && candidate.length >= 3 && !candidate.contains(" ")) return a
        }
        return null
    }

    /** Newest first, unique triggers, capped to [MAX_APPS]. */
    fun trim(list: List<CustomApp>): List<CustomApp> {
        val seen = HashSet<String>()
        val out = ArrayList<CustomApp>()
        for (a in list.sortedByDescending { it.createdAtMs }) {
            if (out.size >= MAX_APPS) break
            val trigger = capTrigger(a.trigger)
            val pkg = a.packageName.trim()
            if (trigger.isEmpty() || pkg.isEmpty()) continue
            if (!seen.add(normalize(trigger))) continue
            out.add(a.copy(trigger = trigger, steps = capSteps(a.steps)))
        }
        return out
    }

    fun toJson(apps: List<CustomApp>): String {
        val arr = JSONArray()
        for (a in apps) {
            val steps = JSONArray()
            for (st in a.steps) steps.put(st)
            arr.put(
                JSONObject()
                    .put("id", a.id)
                    .put("trigger", a.trigger)
                    .put("packageName", a.packageName)
                    .put("appLabel", a.appLabel)
                    .put("steps", steps)
                    .put("createdAtMs", a.createdAtMs)
            )
        }
        return arr.toString()
    }

    fun fromJson(raw: String?): List<CustomApp> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<CustomApp>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val trigger = o.optString("trigger", "").trim()
                val pkg = o.optString("packageName", "").trim()
                if (trigger.isEmpty() || pkg.isEmpty()) continue
                val steps = ArrayList<String>()
                o.optJSONArray("steps")?.let { a -> for (j in 0 until a.length()) a.optString(j, "").takeIf { it.isNotBlank() }?.let { steps.add(it) } }
                out.add(
                    CustomApp(
                        id = o.optString("id", "a$i"),
                        trigger = trigger,
                        packageName = pkg,
                        appLabel = o.optString("appLabel", pkg),
                        steps = steps,
                        createdAtMs = o.optLong("createdAtMs", 0L),
                    )
                )
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }
}

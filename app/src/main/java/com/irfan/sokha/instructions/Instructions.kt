package com.irfan.sokha.instructions

import org.json.JSONArray
import org.json.JSONObject

/** A standing instruction from the owner, e.g. "সবসময় বাংলায় উত্তর দাও". */
data class StandingRule(
    val id: String,
    val text: String,
    val enabled: Boolean = true,
    val builtIn: Boolean = false,
)

/**
 * Pure rules for standing instructions. Active rules always go into the system prompt.
 * No Android imports, so this is unit tested.
 */
object InstructionPolicy {
    const val MAX_RULES = 30
    const val MAX_RULE_CHARS = 200

    /** Ready-made examples shown in the "নির্দেশনা" screen. They start switched off. */
    val DEFAULT_RULES: List<StandingRule> = listOf(
        StandingRule("rule_lang_bn", "সবসময় বাংলায় উত্তর দাও", enabled = false, builtIn = true),
        StandingRule("rule_confirm_send", "কিছু পাঠানোর আগে আমার কাছে জিজ্ঞেস করো", enabled = false, builtIn = true),
        StandingRule("rule_money_stop", "টাকা নিয়ে কথা বললে থামো", enabled = false, builtIn = true),
    )

    fun capRule(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_RULE_CHARS)

    /** Only switched-on, non-empty rules, in the order the owner sees them. */
    fun activeTexts(rules: List<StandingRule>): List<String> =
        rules.filter { it.enabled }.map { capRule(it.text) }.filter { it.isNotEmpty() }.distinct().take(MAX_RULES)

    fun trim(rules: List<StandingRule>): List<StandingRule> {
        val out = ArrayList<StandingRule>(MAX_RULES)
        val seenIds = HashSet<String>()
        for (r in rules) {
            if (out.size >= MAX_RULES) break
            val t = capRule(r.text)
            if (t.isEmpty() || !seenIds.add(r.id)) continue
            out.add(if (t == r.text) r else r.copy(text = t))
        }
        return out
    }

    fun toJson(rules: List<StandingRule>): String {
        val arr = JSONArray()
        for (r in rules) {
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("text", r.text)
                    .put("enabled", r.enabled)
                    .put("builtIn", r.builtIn)
            )
        }
        return arr.toString()
    }

    fun fromJson(raw: String?): List<StandingRule> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<StandingRule>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val text = o.optString("text", "").trim()
                if (text.isEmpty()) continue
                out.add(
                    StandingRule(
                        id = o.optString("id", "r$i"),
                        text = text,
                        enabled = o.optBoolean("enabled", true),
                        builtIn = o.optBoolean("builtIn", false),
                    )
                )
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }
}

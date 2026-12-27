package com.irfan.sokha.memory

import com.irfan.sokha.assistant.OfflineCommandParser
import org.json.JSONArray
import org.json.JSONObject

/** One remembered fact about the owner, his people, apps or habits. Stays on this device. */
data class MemoryEntry(
    val id: String,
    val text: String,
    val category: String = MemoryPolicy.CATEGORY_GENERAL,
    val pinned: Boolean = false,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val topic: String = "",
    val project: String = "",
    val tag: String = "", // personal / business
    val source: String = "",
    val confidence: Int = 100,
    val version: Int = 1,
    val archived: Boolean = false,
    val history: List<String> = emptyList(),
    val conflict: Boolean = false,
    val agentId: String = "",
)

/** Short summary of one past session. At most [MemoryPolicy.MAX_SESSIONS] are kept. */
data class SessionSummary(val id: String, val text: String, val atMs: Long)

/**
 * Pure rules for long-term memory: saving "মনে রাখো ..." commands, picking only the
 * relevant memories for the prompt (keyword overlap + pinned), size caps and trimming.
 * No Android imports, so everything here is unit tested.
 */
object MemoryPolicy {
    const val CATEGORY_PERSON = "person"
    const val CATEGORY_APP = "app"
    const val CATEGORY_HABIT = "habit"
    const val CATEGORY_GENERAL = "general"

    /** Hard caps that keep the memory store small (well under a few MB). */
    const val MAX_MEMORIES = 200
    const val MAX_MEMORY_CHARS = 160
    const val MAX_MEMORY_STORE_CHARS = 40_000
    const val MAX_SESSIONS = 50
    const val MAX_SESSION_CHARS = 200

    /** Prompt budget: only a small part of the store is ever sent to Gemini. */
    const val LIGHT_PROMPT_MEMORY_CHARS = 800
    const val NORMAL_PROMPT_MEMORY_CHARS = 1600

    private val stopWords = setOf(
        "the", "a", "an", "is", "are", "am", "to", "of", "and", "or", "in", "on", "at", "for",
        "my", "me", "i", "you", "it", "that", "this", "with", "what", "who", "how", "please",
        "আমার", "আমি", "আমাকে", "তুমি", "তোমার", "সখা", "এর", "এই", "ও", "এবং", "করে", "করো",
        "একটা", "একটি", "কি", "কী", "যে", "আছে", "হয়", "থেকে", "জন্য", "আর", "না", "টা", "টি", "কে",
    )

    private val rememberPrefixes = listOf(
        "মনে রাখো যে", "মনে রেখো যে", "মনে রাখো,", "মনে রাখো:", "মনে রাখো", "মনে রেখো", "মনে রাখ",
        "মনে রাখবেন", "remember that", "remember,", "remember:", "remember", "keep in mind that",
        "keep in mind", "note that", "note down",
    )

    fun capMemoryText(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_MEMORY_CHARS)

    fun capSessionText(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_SESSION_CHARS)

    /** "মনে রাখো আমার বোনের নাম রিতা" -> "আমার বোনের নাম রিতা". Null if not a remember command. */
    fun parseRemember(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()
        for (p in rememberPrefixes) {
            if (!lower.startsWith(p)) continue
            // Avoid "মনে রাখার ..." style words that are not a command.
            if (trimmed.length > p.length && !trimmed[p.length].let { it == ' ' || it == ',' || it == ':' || it == '।' || it == '-' }) continue
            var rest = trimmed.substring(p.length).trim()
            rest = rest.trimStart(',', ':', '-', '—', '।', ' ')
            rest = rest.removePrefix("যে ").trim()
            rest = rest.trimStart(',', ':', '-', '—', '।', ' ')
            if (rest.length >= 2) return capMemoryText(rest)
        }
        return null
    }

    /** Rough category for a saved fact (used only for grouping in the memory screen). */
    fun guessCategory(text: String): String {
        val s = OfflineCommandParser.normalize(text)
        val personWords = listOf(
            "নাম", "বোন", "ভাই", "বাবা", "আম্মু", "আব্বু", "মায়ের", "মাকে", "মা কে", "স্ত্রী", "স্বামী", "ছেলে", "মেয়ে",
            "জন্মদিন", "নাম্বার", "ফোন", "wife", "husband", "sister", "brother", "mother", "father",
            "friend", "birthday", "number", "phone",
        )
        if (personWords.any { s.contains(it) }) return CATEGORY_PERSON
        val appWords = listOf("অ্যাপ", "app", "ফেসবুক", "হোয়াটসঅ্যাপ", "ইউটিউব", "স্টুডিও", "ইনস্টাগ্রাম", "টিকটক", "টেলিগ্রাম", "facebook", "whatsapp", "youtube", "instagram")
        if (appWords.any { s.contains(it) }) return CATEGORY_APP
        val habitWords = listOf("প্রতিদিন", "সবসময়", "রোজ", "সকালে", "রাতে", "habit", "daily", "usually", "every day")
        if (habitWords.any { s.contains(it) }) return CATEGORY_HABIT
        return CATEGORY_GENERAL
    }

    /** True when the text is a durable fact worth saving on its own (name, phone, routine, preference, standing task). */
    fun isDurableFact(text: String): Boolean {
        val s = OfflineCommandParser.normalize(text).lowercase()
        if (s.length < 4) return false
        if (s.contains("?") || s.contains("কী") || s.contains("what") || s.contains("কেমন")) return false
        val durable = listOf(
            "আমার", "নাম", "ফোন", "নম্বর", "ইমেইল", "ঠিকানা", "রুটিন", "প্রতিদিন", "পছন্দ", "রোজ",
            "name", "phone", "number", "email", "address", "routine", "every day", "daily", "prefer",
            "অ্যাকাউন্ট", "account",
        )
        return durable.any { s.contains(it) }
    }

    /** Compact digest for a prompt: relevant facts plus the last few task outcomes. */
    fun memoryDigest(
        items: List<MemoryEntry>,
        sessions: List<SessionSummary>,
        query: String,
        lightMode: Boolean,
    ): List<String> {
        val out = promptLines(items, query, lightMode).toMutableList()
        val maxChars = if (lightMode) LIGHT_PROMPT_MEMORY_CHARS else NORMAL_PROMPT_MEMORY_CHARS
        var used = out.sumOf { it.length + 2 }
        for (s in sessions.sortedByDescending { it.atMs }.take(5)) {
            val t = capSessionText(s.text)
            if (t.isBlank()) continue
            val line = "Task outcome: $t"
            if (used + line.length > maxChars) break
            out.add(line)
            used += line.length
        }
        return out
    }

    fun tokens(text: String): Set<String> {
        val norm = OfflineCommandParser.normalize(text)
        val out = HashSet<String>()
        for (w in norm.split(' ')) {
            val t = w.trim()
            if (t.length < 2 || t in stopWords) continue
            out.add(t)
        }
        return out
    }

    private fun relevance(entryText: String, queryTokens: Set<String>): Int {
        if (queryTokens.isEmpty()) return 0
        val norm = OfflineCommandParser.normalize(entryText)
        val entryTokens = tokens(entryText)
        var score = 0
        for (q in queryTokens) {
            if (q in entryTokens) {
                score += 3
                continue
            }
            if (q.length >= 3 && norm.contains(q)) {
                score += 2
                continue
            }
            if (q.length >= 3 && entryTokens.any { it.length >= 3 && q.contains(it) }) score += 1
        }
        return score
    }

    /** Pinned memories first, then the ones with keyword overlap, newest first on a tie. */
    fun rank(items: List<MemoryEntry>, query: String): List<MemoryEntry> {
        val qTokens = tokens(query)
        val visible = items.filter { !it.archived }
        val pinned = visible.filter { it.pinned && it.text.isNotBlank() }.sortedByDescending { it.updatedAtMs }
        val relevant = visible.filter { !it.pinned && it.text.isNotBlank() }
            .map { it to relevance(it.text, qTokens) }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<MemoryEntry, Int>> { it.second }.thenByDescending { it.first.updatedAtMs })
            .map { it.first }
        return pinned + relevant
    }

    /** Only the relevant, capped lines that go into the system prompt. */
    fun promptLines(items: List<MemoryEntry>, query: String, lightMode: Boolean): List<String> {
        val maxChars = if (lightMode) LIGHT_PROMPT_MEMORY_CHARS else NORMAL_PROMPT_MEMORY_CHARS
        val out = ArrayList<String>()
        var used = 0
        for (m in rank(items, query)) {
            val text = capMemoryText(m.text)
            if (text.isEmpty()) continue
            if (used + text.length > maxChars) continue
            out.add(text)
            used += text.length
            if (used >= maxChars) break
        }
        return out
    }

    /** Keeps pinned and newest memories within count and character caps. */
    fun trimMemories(items: List<MemoryEntry>): List<MemoryEntry> {
        val sorted = items.filter { it.text.isNotBlank() }
            .sortedWith(compareByDescending<MemoryEntry> { it.pinned }.thenByDescending { it.updatedAtMs })
        val out = ArrayList<MemoryEntry>(MAX_MEMORIES)
        var total = 0
        for (m in sorted) {
            if (out.size >= MAX_MEMORIES) break
            val t = capMemoryText(m.text)
            if (t.isEmpty()) continue
            if (total + t.length > MAX_MEMORY_STORE_CHARS) continue
            total += t.length
            out.add(if (t == m.text) m else m.copy(text = t))
        }
        return out
    }

    fun trimSessions(list: List<SessionSummary>): List<SessionSummary> =
        list.filter { it.text.isNotBlank() }.map { it.copy(text = capSessionText(it.text)) }.takeLast(MAX_SESSIONS)

    fun buildSessionSummary(userMessages: List<String>, lastReply: String): String {
        val asked = userMessages.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" / ")
        val parts = ArrayList<String>(2)
        if (asked.isNotBlank()) parts.add("ব্যবহারকারী: $asked")
        if (lastReply.isNotBlank()) parts.add("সখা: ${lastReply.trim()}")
        return capSessionText(parts.joinToString(" | "))
    }

    // ------------------------------------------------------------------ JSON

    fun memoriesToJson(items: List<MemoryEntry>): String {
        val arr = JSONArray()
        for (m in items) {
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("text", m.text)
                    .put("category", m.category)
                    .put("pinned", m.pinned)
                    .put("createdAtMs", m.createdAtMs)
                    .put("updatedAtMs", m.updatedAtMs)
                    .put("topic", m.topic)
                    .put("project", m.project)
                    .put("tag", m.tag)
                    .put("source", m.source)
                    .put("confidence", m.confidence)
                    .put("version", m.version)
                    .put("archived", m.archived)
                    .put("history", org.json.JSONArray(m.history))
                    .put("conflict", m.conflict)
                    .put("agentId", m.agentId)
            )
        }
        return arr.toString()
    }

    fun memoriesFromJson(raw: String?): List<MemoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<MemoryEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val text = o.optString("text", "").trim()
                if (text.isEmpty()) continue
                out.add(
                    MemoryEntry(
                        id = o.optString("id", "m$i"),
                        text = text,
                        category = o.optString("category", CATEGORY_GENERAL),
                        pinned = o.optBoolean("pinned", false),
                        createdAtMs = o.optLong("createdAtMs", 0L),
                        updatedAtMs = o.optLong("updatedAtMs", 0L),
                        topic = o.optString("topic", ""),
                        project = o.optString("project", ""),
                        tag = o.optString("tag", ""),
                        source = o.optString("source", ""),
                        confidence = o.optInt("confidence", 100),
                        version = o.optInt("version", 1),
                        archived = o.optBoolean("archived", false),
                        history = run { val a = o.optJSONArray("history"); val l = mutableListOf<String>(); if (a != null) for (i in 0 until a.length()) l.add(a.optString(i)); l },
                        conflict = o.optBoolean("conflict", false),
                        agentId = o.optString("agentId", ""),
                    )
                )
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun sessionsToJson(list: List<SessionSummary>): String {
        val arr = JSONArray()
        for (s in list) arr.put(JSONObject().put("id", s.id).put("text", s.text).put("atMs", s.atMs))
        return arr.toString()
    }

    fun sessionsFromJson(raw: String?): List<SessionSummary> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<SessionSummary>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val text = o.optString("text", "").trim()
                if (text.isEmpty()) continue
                out.add(SessionSummary(o.optString("id", "s$i"), text, o.optLong("atMs", 0L)))
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun isSensitive(text: String): Boolean {
        val s = text.lowercase()
        val keys = listOf("otp", "পাসওয়ার্ড", "password", "পিন", "pin", "secret", "token", "cvv", "কার্ড")
        return keys.any { s.contains(it) }
    }

    // ---------------------------------------------------------------- follow-up commands

    sealed class MemoryFollowUp {
        data class Correct(val id: String, val text: String = "") : MemoryFollowUp()
        data class Forget(val id: String) : MemoryFollowUp()
        data class Archive(val id: String) : MemoryFollowUp()
        data class Restore(val id: String) : MemoryFollowUp()
        data object Dedupe : MemoryFollowUp()
        data class Backup(val json: String? = null) : MemoryFollowUp()
        data class RestoreBackup(val json: String) : MemoryFollowUp()
        data object Unknown : MemoryFollowUp()
    }

    fun parseMemoryFollowUp(raw: String): MemoryFollowUp {
        val text = raw.trim()
        if (text.isEmpty()) return MemoryFollowUp.Unknown
        if (text.contains("{") || text.contains("[")) return MemoryFollowUp.RestoreBackup(text)
        val n = OfflineCommandParser.normalize(text).lowercase()
        fun restAfter(vararg keys: String): String {
            for (k in keys) {
                val idx = n.indexOf(k)
                if (idx >= 0) return text.substring(idx + k.length).trim()
            }
            return text
        }
        fun idAndText(rest: String): Pair<String, String> {
            val parts = rest.trim().split(Regex("\\s+"), limit = 2)
            return parts.getOrElse(0) { "" } to parts.getOrElse(1) { "" }.trim()
        }
        return when {
            n.contains("সংশোধন") || n.contains("correct") -> {
                val (id, newText) = idAndText(restAfter("সংশোধন", "correct"))
                MemoryFollowUp.Correct(id, newText)
            }
            n.contains("ভুলে") || n.contains("forget") || n.contains("delete memory") -> {
                val (id, _) = idAndText(restAfter("ভুলে", "forget", "delete"))
                MemoryFollowUp.Forget(id)
            }
            n.contains("আর্কাইভ") || n.contains("archive") -> {
                val (id, _) = idAndText(restAfter("আর্কাইভ", "archive"))
                MemoryFollowUp.Archive(id)
            }
            n.contains("রিস্টোর") || n.contains("restore") -> {
                if (text.contains("{") || text.contains("[")) MemoryFollowUp.RestoreBackup(text)
                else {
                    val (id, _) = idAndText(restAfter("রিস্টোর", "restore"))
                    MemoryFollowUp.Restore(id)
                }
            }
            n.contains("ডুপ্লিকেট") || n.contains("dedupe") || n.contains("merge") || n.contains("মার্জ") -> MemoryFollowUp.Dedupe
            n.contains("ব্যাকআপ") || n.contains("backup") || n.contains("export") -> {
                if (text.contains("{") || text.contains("[")) MemoryFollowUp.RestoreBackup(text)
                else MemoryFollowUp.Backup(text)
            }
            else -> MemoryFollowUp.Unknown
        }
    }

    fun parseMemoryCommand(raw: String): MemoryFollowUp = parseMemoryFollowUp(raw)
    fun parseMemoryFollowup(raw: String): MemoryFollowUp = parseMemoryFollowUp(raw)
}
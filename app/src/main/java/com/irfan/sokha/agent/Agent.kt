package com.irfan.sokha.agent

import com.irfan.sokha.assistant.SokhaEngine
import com.irfan.sokha.audit.AuditLog
import com.irfan.sokha.memory.MemoryStore
import com.irfan.sokha.task.TaskJournal
import kotlinx.coroutines.delay
import java.util.concurrent.ConcurrentHashMap

data class Agent(
    val id: String,
    val nameBn: String,
    val key: String,
    val category: String,
    val descriptionBn: String,
    val skillTags: List<String>,
    val allowedTools: List<String>,
    val permissionLevel: Int,
    val memoryScope: String,
) {
    val rolePrompt: String
        get() = "তুমি $nameBn, $category বিভাগের একজন সহায়ক। $descriptionBn তুমি শুধু পরামর্শ দেবে এবং কোনো কাজ সম্পন্ন হয়েছে বলবে না যদি টুল না চলে।"
}

data class AgentRun(
    val agent: Agent,
    val output: String,
    val success: Boolean,
    val error: String? = null,
    val cached: Boolean = false,
)

data class TeamResult(
    val task: String,
    val agents: List<Agent>,
    val runs: List<AgentRun>,
    val finalAnswer: String,
    val missing: List<String> = emptyList(),
    val durationMs: Long = 0L,
)

interface AgentGateway {
    suspend fun chooseAgents(task: String, candidates: List<Agent>): List<String>
    suspend fun runAgent(agent: Agent, task: String, sharedContext: String): String
    suspend fun merge(task: String, runs: List<AgentRun>): String
}

class GeminiAgentGateway(
    private val prefs: com.irfan.sokha.data.SokhaPrefs,
) : AgentGateway {
    private fun key(): String? = com.irfan.sokha.ai.KeyRotation.pick(prefs.keys, prefs.currentKeyId, System.currentTimeMillis())?.key

    override suspend fun chooseAgents(task: String, candidates: List<Agent>): List<String> {
        val k = key() ?: return candidates.take(3).map { it.id }
        val list = candidates.joinToString("\n") { "${it.id}: ${it.nameBn} (${it.category}) tags=${it.skillTags.joinToString(",")}" }
        val prompt = "তুমি এজেন্ট নির্বাচক। কাজ: $task\nএজেন্টগুলো:\n$list\nসবচেয়ে প্রাসঙ্গিক 2 থেকে 5টির id JSON array হিসেবে দাও। শুধু JSON array।"
        val res = com.irfan.sokha.ai.GeminiClient.generate(k, "gemini-2.5-flash-lite", prompt, listOf(com.irfan.sokha.ai.GeminiClient.Turn("user", task)), null, 20_000)
        val text = com.irfan.sokha.ai.GeminiClient.extractText(res.body) ?: return candidates.take(3).map { it.id }
        val ids = try {
            val arr = org.json.JSONArray(text.trim().removePrefix("```json").removeSuffix("```").trim())
            (0 until arr.length()).map { arr.optString(it) }
        } catch (e: Exception) {
            Regex("\"([^\"]+)\"").findAll(text).map { it.groupValues[1] }.toList()
        }
        return ids.ifEmpty { candidates.take(3).map { it.id } }
    }

    override suspend fun runAgent(agent: Agent, task: String, sharedContext: String): String {
        val k = key() ?: throw IllegalStateException("no key")
        val prompt = "তুমি ${agent.nameBn}। ${agent.rolePrompt}\nকাজ: $task\nপ্রসঙ্গ: $sharedContext\nবাংলায় সংক্ষিপ্ত উত্তর দাও, সর্বোচ্চ 6 বাক্য। কোনো কাজ সম্পন্ন হয়েছে বলবে না যদি টুল না চলে।"
        val res = com.irfan.sokha.ai.GeminiClient.generate(k, prefs.model, prompt, listOf(com.irfan.sokha.ai.GeminiClient.Turn("user", task)), null, 30_000)
        if (res.code !in 200..299) throw IllegalStateException(com.irfan.sokha.ai.GeminiClient.errorMessage(res.body) ?: "http ${res.code}")
        return com.irfan.sokha.ai.GeminiClient.extractText(res.body)?.trim() ?: throw IllegalStateException("empty")
    }

    override suspend fun merge(task: String, runs: List<AgentRun>): String {
        val k = key() ?: return localMerge(task, runs)
        val body = runs.joinToString("\n") { "- ${it.agent.nameBn}: ${it.output}" }
        val prompt = "নিচের এজেন্ট উত্তরগুলো একত্র করে একটি চূড়ান্ত বাংলা উত্তর দাও। কাজ: $task\n$body\nচূড়ান্ত উত্তর সংক্ষিপ্ত রাখো।"
        val res = com.irfan.sokha.ai.GeminiClient.generate(k, "gemini-2.5-flash-lite", prompt, listOf(com.irfan.sokha.ai.GeminiClient.Turn("user", task)), null, 30_000)
        return com.irfan.sokha.ai.GeminiClient.extractText(res.body)?.trim() ?: localMerge(task, runs)
    }
}

private fun localMerge(task: String, runs: List<AgentRun>): String {
    val lines = runs.map { "${it.agent.nameBn}: ${it.output.ifBlank { "কোনো উত্তর নেই" }}" }
    return "টিম ফলাফল:\n" + lines.joinToString("\n") + "\nচূড়ান্ত: " + runs.map { it.output }.filter { it.isNotBlank() }.joinToString(" ")
}

object AgentCatalog {
    private val suffixes = listOf("পরামর্শদাতা", "বিশেষজ্ঞ", "সহকারী", "প্রশিক্ষক", "বিশ্লেষক", "পরিকল্পক", "সমন্বয়কারী", "মূল্যায়নকারী", "গবেষক", "লেখক")
    private val categories = listOf(
        "স্বাস্থ্য", "শিক্ষা", "আইন", "ব্যবসা", "হিসাব", "মার্কেটিং", "বিক্রয়", "কোডিং", "ডিজাইন", "ভিডিও",
        "ছবি", "অডিও", "লেখা", "গবেষণা", "ডেটা", "নিরাপত্তা", "কৃষি", "বাড়ি", "ভ্রমণ", "খাদ্য",
        "কেনাকাটা", "সরকারি", "ধর্ম", "খেলাধুলা", "সাধারণ"
    )
    private val disabled = ConcurrentHashMap.newKeySet<String>()
    private val cached: List<Agent> by lazy { build() }

    private fun build(): List<Agent> {
        val out = mutableListOf<Agent>()
        var n = 1
        for (cat in categories) {
            for (s in suffixes) {
                for (v in 1..4) {
                    val id = "ag_" + n.toString().padStart(4, '0')
                    out.add(Agent(
                        id = id,
                        nameBn = "$cat $s $v",
                        key = "${cat}_${s}_$v".lowercase(),
                        category = cat,
                        descriptionBn = "$cat বিভাগের $s সহায়ক নম্বর $v।",
                        skillTags = listOf(cat, s, "agent"),
                        allowedTools = listOf("chat", "memory"),
                        permissionLevel = 1,
                        memoryScope = cat,
                    ))
                    n++
                }
            }
        }
        return out.take(1000)
    }

    fun all(): List<Agent> = cached

    fun count(): Int = all().size

    fun find(name: String): Agent? {
        val q = name.trim().lowercase()
        if (q.isEmpty()) return null
        return all().firstOrNull { it.nameBn.lowercase().contains(q) || it.id == name.trim() } ?: all().firstOrNull { it.nameBn.lowercase().startsWith(q) }
    }

    fun search(query: String): List<Agent> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return all().take(20)
        return all().filter { isEnabled(it) && (it.nameBn.lowercase().contains(q) || it.category.lowercase().contains(q) || it.skillTags.any { t -> t.lowercase().contains(q) } || it.descriptionBn.lowercase().contains(q)) }
    }

    fun isEnabled(agent: Agent): Boolean = !disabled.contains(agent.id)

    fun setEnabled(nameOrId: String, enabled: Boolean): Boolean {
        val a = find(nameOrId) ?: return false
        if (enabled) disabled.remove(a.id) else disabled.add(a.id)
        return true
    }

    fun select(task: String, max: Int = 5): List<Agent> {
        val tokens = task.split(Regex("\\s+")).map { it.trim() }.filter { it.length > 1 }
        val candidates = all().filter { isEnabled(it) }
        val scored = candidates.map { a ->
            val score = tokens.sumOf { t ->
                var s = 0
                if (a.nameBn.contains(t, ignoreCase = true)) s += 3
                if (a.category.contains(t, ignoreCase = true)) s += 2
                if (a.skillTags.any { it.contains(t, ignoreCase = true) }) s += 2
                if (a.descriptionBn.contains(t, ignoreCase = true)) s += 1
                s
            }
            score to a
        }.sortedWith(compareByDescending<Pair<Int, Agent>> { it.first }.thenBy { it.second.id })
        val chosen = if (scored.any { it.first > 0 }) scored.filter { it.first > 0 }.take(max.coerceIn(2, 5)) else scored.take(max.coerceIn(2, 5))
        return chosen.map { it.second }.ifEmpty { candidates.take(2) }
    }
}


class AgentOrchestrator(
    private val gateway: AgentGateway,
    private val auditLog: AuditLog? = null,
    private val taskJournal: TaskJournal? = null,
    private val memoryStore: MemoryStore? = null,
    private val engine: SokhaEngine? = null,
    private val summaryCache: AgentSummaryCache = AgentSummaryCache(),
) {
    var lastResult: TeamResult? = null
    private var lastTask: String? = null
    val cache: AgentSummaryCache get() = summaryCache

    fun clearCache() = summaryCache.clear()

    suspend fun run(task: String, singleAgentName: String? = null, force: Boolean = false, sharedContext: String = ""): TeamResult {
        if (lastTask != task) { summaryCache.clear(); lastTask = task }
        val start = System.currentTimeMillis()
        val agents = if (!singleAgentName.isNullOrBlank()) {
            AgentCatalog.find(singleAgentName)?.let { listOf(it) } ?: AgentCatalog.select(task, 3)
        } else {
            AgentCatalog.select(task, 5)
        }
        val candidates = if (agents.size > 5) agents.take(5) else agents
        val chosenIds = try { gateway.chooseAgents(task, candidates.take(8).ifEmpty { AgentCatalog.all().take(8) }) } catch (e: Exception) { candidates.map { it.id } }
        val chosen = (candidates.take(8).ifEmpty { AgentCatalog.all().take(8) }).filter { chosenIds.contains(it.id) }.ifEmpty { candidates.take(3) }.take(5)
        val finalAgents = if (chosen.size < 2 && singleAgentName.isNullOrBlank()) chosen + AgentCatalog.all().take(2 - chosen.size) else chosen
        val taskEntryId = "t" + System.currentTimeMillis().toString(36)
        try { taskJournal?.add(com.irfan.sokha.task.TaskEntry(id = taskEntryId, asked = task, plan = "team: " + finalAgents.joinToString { it.nameBn }, atMs = start)) } catch (e: Exception) { }

        val runs = mutableListOf<AgentRun>()
        val missing = mutableListOf<String>()
        var anyCacheHit = false
        for (agent in finalAgents) {
            var output = ""
            var success = false
            var error: String? = null
            var cached = false
            val cacheKey = agent.id + "\u0001" + task + "\u0001" + sharedContext
            val hit = summaryCache.get(cacheKey)
            if (hit != null) {
                output = hit
                success = true
                cached = true
                anyCacheHit = true
            } else {
                repeat(2) { attempt ->
                    if (success) return@repeat
                    try {
                        output = gateway.runAgent(agent, task, sharedContext)
                        success = true
                    } catch (e: Exception) {
                        error = e.message ?: "error"
                        if (attempt == 0) try { kotlinx.coroutines.delay(300) } catch (ex: Exception) { }
                    }
                }
                if (success) summaryCache.put(cacheKey, output)
            }
            if (!success) missing.add(agent.nameBn)
            runs.add(AgentRun(agent, output, success, error, cached))
            try { auditLog?.append("agent_run", "${agent.id} ${agent.nameBn}: ${if (success) output.take(80) else "failed: $error"}") } catch (e: Exception) { }
        }
        val finalAnswer = try { gateway.merge(task, runs) } catch (e: Exception) { localMerge(task, runs) }
        val duration = System.currentTimeMillis() - start
        try { taskJournal?.update(taskEntryId, result = finalAnswer, durationMs = duration, errors = missing.joinToString(", "), status = if (missing.isEmpty()) "done" else "partial", cacheHit = anyCacheHit) } catch (e: Exception) { }
        try { memoryStore?.add("Team result for $task: $finalAnswer", source = "agent-team", tag = "team", agentId = "team") } catch (e: Exception) { }
        val result = TeamResult(task = task, agents = finalAgents, runs = runs, finalAnswer = finalAnswer, missing = missing, durationMs = duration)
        lastResult = result
        try { engine?.setLastTeamResult(result) } catch (e: Exception) { }
        try { engine?.clearLargeTaskContext() } catch (e: Exception) { }
        return result
    }
}
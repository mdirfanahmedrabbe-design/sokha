package com.irfan.sokha.task

import com.irfan.sokha.audit.AuditLog
import kotlinx.coroutines.delay

data class UnknownTaskStep(
    val name: String,
    val status: String,
    val result: String,
    val durationMs: Long,
    val attempts: Int = 1,
    val error: String = "",
)

data class UnknownTaskResult(
    val task: String,
    val understanding: String,
    val steps: List<UnknownTaskStep>,
    val finalAnswer: String,
    val success: Boolean,
    val durationMs: Long,
)

interface UnknownTaskGateway {
    suspend fun understand(request: String): String
    suspend fun plan(request: String, understanding: String): List<String>
    suspend fun research(request: String, step: String): String
    suspend fun execute(request: String, step: String): String
    suspend fun verify(request: String, results: List<String>): Boolean
}

typealias UnknownTaskRunnerGateway = UnknownTaskGateway
typealias TaskPipelineGateway = UnknownTaskGateway
typealias UnknownTaskEngineGateway = UnknownTaskGateway

class UnknownTaskPipeline(
    private val gateway: UnknownTaskGateway,
    private val taskJournal: TaskJournal? = null,
    private val auditLog: AuditLog? = null,
    private val memoryStore: com.irfan.sokha.memory.MemoryStore? = null,
) {
    suspend fun run(request: String): UnknownTaskResult {
        val start = System.currentTimeMillis()
        val taskId = taskJournal?.queue(request, "unknown-task") ?: ("u" + start.toString(36))
        taskJournal?.markRunning(taskId)
        val understanding = try {
            gateway.understand(request).trim().ifBlank { request }
        } catch (e: Exception) {
            trBn("বোঝা যায়নি: ${e.message ?: "error"}", "Could not understand: ${e.message ?: "error"}")
        }
        val planned = try {
            gateway.plan(request, understanding).map { it.trim() }.filter { it.isNotBlank() }
        } catch (e: Exception) {
            emptyList()
        }
        val stepsToRun = planned.ifEmpty { listOf("কাজটি বোঝা এবং উত্তর দেওয়া") }

        val stepResults = mutableListOf<UnknownTaskStep>()
        val outputs = mutableListOf<String>()
        for (step in stepsToRun) {
            val stepStart = System.currentTimeMillis()
            val research = try {
                gateway.research(request, step).trim()
            } catch (e: Exception) {
                ""
            }
            var output = ""
            var error = ""
            var success = false
            var attempts = 0
            repeat(2) { attempt ->
                if (success) return@repeat
                attempts++
                try {
                    val result = gateway.execute(request, step).trim()
                    if (result.isBlank()) throw IllegalStateException("no tool ran")
                    output = result
                    success = true
                } catch (e: Exception) {
                    error = e.message ?: "error"
                    if (attempt == 0) delay(300)
                }
            }
            val combined = buildString {
                if (research.isNotBlank()) append("research: ").append(research).append(" | ")
                append(if (success) output else "ব্যর্থ: $error")
                if (research.isBlank()) append(" (কোনো রিসার্চ টুল চলেনি)")
                if (!success) append(" (কোনো টুল সফল হয়নি)")
            }
            stepResults.add(
                UnknownTaskStep(
                    name = step,
                    status = if (success) "done" else "failed",
                    result = combined,
                    durationMs = System.currentTimeMillis() - stepStart,
                    attempts = attempts,
                    error = error,
                )
            )
            outputs.add(combined)
            try {
                auditLog?.append("unknown_step", "$step: ${if (success) "done" else "failed"}")
            } catch (e: Exception) {
            }
            try {
                taskJournal?.update(taskId, result = outputs.joinToString("\n"), status = "running")
            } catch (e: Exception) {
            }
        }

        val verified = try {
            gateway.verify(request, outputs)
        } catch (e: Exception) {
            outputs.isNotEmpty() && outputs.none { it.contains("ব্যর্থ") }
        }
        val hasFailure = stepResults.any { it.status != "done" }
        val finalAnswer = if (verified && !hasFailure) {
            "অজানা কাজ সম্পন্ন: " + outputs.joinToString("; ")
        } else if (outputs.isNotEmpty()) {
            "আংশিক ফলাফল: " + outputs.joinToString("; ") + ". বাদ পড়েছে: " + stepResults.filter { it.status != "done" }.joinToString(", ") { it.name }
        } else {
            "কোনো টুল চলেনি, তাই কাজ সম্পন্ন হয়নি।"
        }
        val status = if (verified && !hasFailure) "done" else if (outputs.isNotEmpty()) "partial" else "failed"
        val errors = stepResults.filter { it.status != "done" }.joinToString(", ") { it.name }
        taskJournal?.complete(taskId, result = finalAnswer, durationMs = System.currentTimeMillis() - start, errors = errors, status = status)
        try {
            memoryStore?.add("Unknown task result for $request: $finalAnswer", source = "unknown-task", tag = "task")
        } catch (e: Exception) {
        }
        return UnknownTaskResult(
            task = request,
            understanding = understanding,
            steps = stepResults,
            finalAnswer = finalAnswer,
            success = verified && !hasFailure,
            durationMs = System.currentTimeMillis() - start,
        )
    }

    private fun trBn(bn: String, en: String): String = bn
}

typealias UnknownTaskRunner = UnknownTaskPipeline
typealias TaskPipeline = UnknownTaskPipeline
typealias UnknownTaskEngine = UnknownTaskPipeline
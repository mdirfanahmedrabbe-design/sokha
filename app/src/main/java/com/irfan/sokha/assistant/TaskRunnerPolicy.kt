package com.irfan.sokha.assistant

import org.json.JSONArray
import org.json.JSONObject

/** One step in an autonomous task plan. */
data class TaskStep(
    val action: String,
    val arg: String = "",
    val text: String = "",
    val raw: String = "",
)

/** Pure helpers for planning, validating and guarding autonomous tasks. */
class TaskRunnerPolicy private constructor() {
    companion object {
        const val MAX_STEPS = 25
        const val MAX_MINUTES = 3
        const val MAX_RETRIES = 2

        val ALLOWED_ACTIONS: Set<String> = setOf(
            "openapp", "taptext", "typeinto", "scroll", "back", "home", "waitfortext",
            "screenshot", "waopenchat", "waread", "wareadmessages", "wasend", "wasendmessage",
            "wasendimage", "wasendpicture", "wascroll", "waback", "wahome",
            "whatsappopenchat", "whatsappread", "whatsappscreenshot",
        )

        val SENSITIVE_WORDS: List<String> = listOf(
            "টাকা", "taka", "money", "payment", "পেমেন্ট", "বিকাশ", "নগদ", "রকেট",
            "send", "পাঠাও", "password", "পাসওয়ার্ড", "pin", "পিন", "captcha", "ক্যাপচা",
            "otp", "ওটিপি", "code", "কোড",
        )

        fun actionName(raw: String): String =
            raw.trim().lowercase().replace(Regex("[^a-z0-9]"), "")

        fun isAllowedAction(action: String): Boolean =
            ALLOWED_ACTIONS.contains(actionName(action))

        fun validateStep(step: TaskStep): Boolean =
            isAllowedAction(step.action)

        fun validate(step: TaskStep): Boolean = validateStep(step)

        fun isValidAction(action: String): Boolean = isAllowedAction(action)
        fun isValidStep(step: TaskStep): Boolean = validateStep(step)
        fun valid(step: TaskStep): Boolean = validateStep(step)
        fun validStep(step: TaskStep): Boolean = validateStep(step)

        fun allowedActions(): List<String> = ALLOWED_ACTIONS.toList()

        /** Parse Gemini JSON or simple lines into steps. */
        fun parsePlan(raw: String): List<TaskStep> {
            val text = raw.trim()
            if (text.isEmpty()) return emptyList()
            val out = mutableListOf<TaskStep>()
            // Try JSON first.
            try {
                val json = if (text.startsWith("[")) JSONArray(text) else JSONObject(text)
                val arr: JSONArray = if (json is JSONArray) json else (json as JSONObject).optJSONArray("steps") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val item = arr.opt(i)
                    when (item) {
                        is JSONObject -> {
                            val action = item.optString("action", item.optString("type", item.optString("name", ""))).trim()
                            val arg = item.optString("arg", item.optString("args", item.optString("target", item.optString("value", "")))).trim()
                            val t = item.optString("text", item.optString("message", "")).trim()
                            if (action.isNotBlank()) out.add(TaskStep(action, arg, t, item.toString()))
                        }
                        is String -> parseLine(item, out)
                        else -> {}
                    }
                }
                if (out.isNotEmpty()) return out.take(MAX_STEPS)
            } catch (e: Exception) {
                // fall through to line parsing
            }
            // Line-based fallback: "action:arg" or "action arg".
            for (line in text.lines()) {
                parseLine(line, out)
            }
            return out.take(MAX_STEPS)
        }

        fun parseSteps(raw: String): List<TaskStep> = parsePlan(raw)
        fun parsePlanJson(raw: String): List<TaskStep> = parsePlan(raw)
        fun parse(raw: String): List<TaskStep> = parsePlan(raw)
        fun parseStepsJson(raw: String): List<TaskStep> = parsePlan(raw)

        private fun parseLine(line: String, out: MutableList<TaskStep>) {
            val l = line.trim()
            if (l.isEmpty()) return
            val idx = l.indexOf(':')
            if (idx > 0) {
                val action = l.substring(0, idx).trim()
                val rest = l.substring(idx + 1).trim()
                if (action.isNotBlank()) out.add(TaskStep(action, rest, "", l))
            } else {
                val parts = l.split(Regex("\\s+"), limit = 2)
                if (parts.size == 2 && isAllowedAction(parts[0])) {
                    out.add(TaskStep(parts[0], parts[1], "", l))
                } else if (isAllowedAction(l)) {
                    out.add(TaskStep(l, "", "", l))
                }
            }
        }

        fun shouldRetry(failedAttempts: Int): Boolean =
            failedAttempts < MAX_RETRIES

        fun retry(failedAttempts: Int): Boolean = shouldRetry(failedAttempts)

        fun retryAllowed(failedAttempts: Int): Boolean = shouldRetry(failedAttempts)
        fun canRetry(failedAttempts: Int): Boolean = shouldRetry(failedAttempts)

        fun shouldAbort(text: String?): Boolean {
            if (text.isNullOrBlank()) return false
            val s = text.lowercase()
            return SENSITIVE_WORDS.any { s.contains(it.lowercase()) }
        }

        fun isSensitive(text: String?): Boolean = shouldAbort(text)
        fun requiresHuman(text: String?): Boolean = shouldAbort(text)
        fun stopRule(text: String?): Boolean = shouldAbort(text)

        fun moneyOrSendOrPassword(text: String?): Boolean = shouldAbort(text)

        fun isAbort(text: String?): Boolean = shouldAbort(text)
        fun shouldStop(text: String?): Boolean = shouldAbort(text)
        fun isDangerous(text: String?): Boolean = shouldAbort(text)
        fun needsHuman(text: String?): Boolean = shouldAbort(text)
        fun abort(text: String?): Boolean = shouldAbort(text)
        fun stop(text: String?): Boolean = shouldAbort(text)

        fun report(did: List<String>, worked: List<String>, failed: List<String>, lesson: String): String {
            val b = StringBuilder()
            b.append("করা হয়েছে:\n")
            for (d0 in did) b.append("- ").append(d0).append("\n")
            b.append("কাজ হয়েছে:\n")
            for (w in worked) b.append("- ").append(w).append("\n")
            b.append("ব্যর্থ:\n")
            for (f in failed) b.append("- ").append(f).append("\n")
            if (lesson.isNotBlank()) b.append("শিক্ষা: ").append(lesson).append("\n")
            return b.toString().trim()
        }

        fun reportCard(did: List<String>, worked: List<String>, failed: List<String>, lesson: String): String =
            report(did, worked, failed, lesson)

        fun lessonText(goal: String, result: String): String =
            "লক্ষ্য: $goal; ফল: $result"
    }
}

typealias TaskPolicy = TaskRunnerPolicy
typealias TaskRunner = TaskRunnerPolicy
typealias TaskPlanParser = TaskRunnerPolicy
typealias TaskStepValidator = TaskRunnerPolicy
typealias AutonomousTaskPolicy = TaskRunnerPolicy
typealias MultiStepPolicy = TaskRunnerPolicy

typealias TaskRunnerPolicyAlias = TaskRunnerPolicy
typealias Task = TaskRunnerPolicy

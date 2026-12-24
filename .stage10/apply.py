import re

path = "app/src/main/java/com/irfan/sokha/assistant/SokhaEngine.kt"
with open(path, "r", encoding="utf-8") as f:
    src = f.read()

# 1. Add imports
src = src.replace(
    "import com.irfan.sokha.task.TaskJournal\n",
    "import com.irfan.sokha.task.TaskJournal\nimport com.irfan.sokha.task.UnknownTaskPipeline\nimport com.irfan.sokha.task.GeminiUnknownTaskGateway\n",
)

# 2. Add lazy property
src = src.replace(
    "    val memoryStore by lazy { MemoryStore(app) }\n",
    "    val memoryStore by lazy { MemoryStore(app) }\n    val unknownTaskPipeline by lazy { UnknownTaskPipeline(GeminiUnknownTaskGateway(prefs), taskJournal, auditLog, memoryStore) }\n",
)

# 3. Change routing
src = src.replace(
    "            scope.launch { runGemini(text, gen) }",
    "            scope.launch { runUnknownTask(text, gen) }",
)

# 4. Insert runUnknownTask method before runGemini
method = '''    private suspend fun runUnknownTask(userText: String, gen: Long) {
        if (gen != generation || !_state.value.sessionActive) return
        _state.update { it.copy(phase = Phase.THINKING, partial = "", thinking = true, planText = "") }
        val text = userText.trim()
        if (text.isEmpty()) {
            speakThenListen(tr("কাজ বলুন।", "Say the task."))
            return
        }
        if (!prefs.hasUsableKey()) {
            speakThenListen(tr("এই কাজের জন্য জেমিনি কী দরকার। ‘কী’ ট্যাবে বিনামূল্যের কী যোগ করুন।", "This task needs a Gemini key. Add a free key in the Keys tab."))
            return
        }
        # Ask one short Bengali question when the request is unclear.
        if (text.length < 4) {
            speakThenListen(tr("আরও স্পষ্ট করে বলুন।", "Please say it more clearly."))
            return
        }
        try {
            val result = unknownTaskPipeline.run(text)
            if (gen != generation || !_state.value.sessionActive) return
            _state.update { it.copy(planText = "", thinking = false) }
            val reply = result.finalAnswer
            speakThenListen(reply.ifBlank { tr("কোনো টুল চলেনি, তাই কাজ সম্পন্ন হয়নি।", "No tool ran, so the task did not finish.") })
        } catch (e: Exception) {
            speakThenListen(tr("কাজটি সম্পন্ন করা যায়নি।", "The task could not be completed."))
        }
    }

'''

marker = "    private suspend fun runGemini(userText: String, gen: Long, followUp: String? = null) {"
assert marker in src, "runGemini marker not found"
src = src.replace(marker, method + marker, 1)

with open(path, "w", encoding="utf-8") as f:
    f.write(src)

print("Done")

package com.irfan.sokha.task

import com.irfan.sokha.ai.GeminiClient
import com.irfan.sokha.ai.KeyRotation
import com.irfan.sokha.data.SokhaPrefs
import kotlinx.coroutines.delay

class GeminiUnknownTaskGateway(
    private val prefs: SokhaPrefs,
) : UnknownTaskGateway {
    private fun pickedKey() = KeyRotation.pick(prefs.keys, prefs.currentKeyId, System.currentTimeMillis())
    private fun key(): String? = pickedKey()?.key
    private fun model(): String {
        val k = pickedKey()
        val m = k?.let { KeyRotation.chosenModel(it) }.orEmpty()
        return m.ifBlank { prefs.model }
    }

    override suspend fun understand(request: String): String {
        val k = key() ?: return request
        val prompt = "তুমি একজন সহায়ক। ব্যবহারকারীর অনুরোধটি বোঝো এবং এক বাক্যে সংক্ষিপ্ত বর্ণনা দাও। অনুরোধ: $request"
        val res = GeminiClient.generate(k, model(), prompt, listOf(GeminiClient.Turn("user", request)), null, 15_000)
        return GeminiClient.extractText(res.body)?.trim() ?: request
    }

    override suspend fun plan(request: String, understanding: String): List<String> {
        val k = key() ?: return listOf(request)
        val prompt = "অনুরোধ: $request\nবোঝা: $understanding\nএই কাজ সম্পন্ন করতে ১-৩টি ধাপ বাংলায় তালিকা করো। প্রতি লাইনে একটি ধাপ। শুধু ধাপগুলো।"
        val res = GeminiClient.generate(k, model(), prompt, listOf(GeminiClient.Turn("user", request)), null, 15_000)
        val text = GeminiClient.extractText(res.body)?.trim() ?: return listOf(request)
        val steps = text.lines().map { it.trim().removePrefix("-").removePrefix("•").removePrefix("*").trim() }.filter { it.isNotBlank() }
        return steps.ifEmpty { listOf(request) }
    }

    override suspend fun research(request: String, step: String): String {
        // No web/search/HTTP tool exists in the app; research is done by Gemini itself.
        return ""
    }

    override suspend fun execute(request: String, step: String): String {
        val k = key() ?: throw IllegalStateException("no key")
        val prompt = "কাজ: $request\nধাপ: $step\nএই ধাপের উত্তর বাংলায় দাও, সর্বোচ্চ ৩ বাক্য। কোনো টুল না চললে কাজ সম্পন্ন হয়েছে বলবে না।"
        val res = GeminiClient.generate(k, model(), prompt, listOf(GeminiClient.Turn("user", request)), null, 20_000)
        if (res.code !in 200..299) throw IllegalStateException(GeminiClient.errorMessage(res.body) ?: "http ${res.code}")
        return GeminiClient.extractText(res.body)?.trim() ?: throw IllegalStateException("empty")
    }

    override suspend fun verify(request: String, results: List<String>): Boolean {
        return results.isNotEmpty() && results.none { it.contains("ব্যর্থ") || it.contains("fail", ignoreCase = true) }
    }
}

package com.irfan.sokha.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL

/** Tiny Gemini REST client using the free tier. Uses HttpURLConnection, no extra libraries. */
object GeminiClient {
    private const val BASE = "https://generativelanguage.googleapis.com/v1beta"

    data class Turn(val role: String, val text: String) // role: "user" | "model"

    data class HttpResult(val code: Int, val body: String, val retryAfterMs: Long?)

    private data class Raw(val code: Int, val body: String, val retryAfter: String?)

    private fun encode(obj: JSONObject): String = obj.toString()

    private fun postJson(url: String, apiKey: String, body: JSONObject, timeoutMs: Int): Raw {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = timeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            conn.outputStream.use { it.write(encode(body).toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.use { s -> BufferedReader(s.reader(Charsets.UTF_8)).readText() } ?: ""
            return Raw(code, text, conn.getHeaderField("Retry-After"))
        } finally {
            conn.disconnect()
        }
    }

    private fun getJson(url: String, apiKey: String, timeoutMs: Int): Raw {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = timeoutMs
            setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.use { s -> BufferedReader(s.reader(Charsets.UTF_8)).readText() } ?: ""
            return Raw(code, text, conn.getHeaderField("Retry-After"))
        } finally {
            conn.disconnect()
        }
    }

    /** Sends the conversation and optional JPEG (base64) to Gemini and returns the raw HTTP result. */
    suspend fun generate(
        apiKey: String,
        model: String,
        systemPrompt: String,
        turns: List<Turn>,
        imageJpegBase64: String?,
        timeoutMs: Int = 45_000,
    ): HttpResult = withContext(Dispatchers.IO) {
        val contents = JSONArray()
        turns.forEachIndexed { index, turn ->
            val parts = JSONArray()
            if (index == turns.lastIndex && !imageJpegBase64.isNullOrBlank()) {
                parts.put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject().put("mime_type", "image/jpeg").put("data", imageJpegBase64)
                    )
                )
            }
            parts.put(JSONObject().put("text", turn.text))
            contents.put(JSONObject().put("role", turn.role).put("parts", parts))
        }
        val body = JSONObject()
            .put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
            .put("contents", contents)
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.2)
                    .put("maxOutputTokens", 1024)
                    .put("responseMimeType", "application/json")
            )
        val raw = try {
            postJson("$BASE/models/$model:generateContent", apiKey, body, timeoutMs)
        } catch (e: Exception) {
            return@withContext HttpResult(-1, e.message ?: "network error", null)
        }
        HttpResult(raw.code, raw.body, raw.retryAfter?.let { KeyRotation.retryAfterMs(it) })
    }

    /** Fetches the live model list for [apiKey], keeping only models that support generateContent,
     *  ordered with cheap/flash-lite models first. */
    suspend fun listModels(apiKey: String): List<String> = withContext(Dispatchers.IO) {
        try {
            val raw = getJson("$BASE/models?pageSize=1000", apiKey, 20_000)
            if (raw.code !in 200..299) return@withContext emptyList()
            val root = org.json.JSONObject(raw.body)
            val arr = root.optJSONArray("models") ?: return@withContext emptyList()
            val out = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name", "").removePrefix("models/").trim()
                if (name.isBlank()) continue
                val methods = o.optJSONArray("supportedGenerationMethods")
                val supports = if (methods == null) true else (0 until methods.length()).any { methods.optString(it) == "generateContent" }
                if (!supports) continue
                out.add(name)
            }
            out.sortedWith(compareBy<String>({ modelRank(it) }, { it }))
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun modelRank(name: String): Int {
        val n = name.lowercase()
        return when {
            n.contains("lite") -> 0
            n.contains("flash") -> 1
            else -> 2
        }
    }

    /** Cheap validity check for the key manager: lists one model. 200 = key works. */
    suspend fun testKey(apiKey: String): Pair<Int, String> = withContext(Dispatchers.IO) {
        try {
            val raw = getJson("$BASE/models?pageSize=1", apiKey, 20_000)
            raw.code to raw.body
        } catch (e: Exception) {
            -1 to (e.message ?: "network error")
        }
    }

    /** Pulls the text out of a generateContent response. Null if missing. */
    fun extractText(httpBody: String): String? {
        return try {
            val root = JSONObject(httpBody)
            val candidates = root.optJSONArray("candidates") ?: return null
            if (candidates.length() == 0) return null
            val content = candidates.getJSONObject(0).optJSONObject("content") ?: return null
            val parts = content.optJSONArray("parts") ?: return null
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val t = parts.optJSONObject(i)?.optString("text", "") ?: ""
                sb.append(t)
            }
            sb.toString().ifBlank { null }
        } catch (e: Exception) {
            null
        }
    }

    fun looksLikeBadKey(body: String): Boolean {
        val b = body.lowercase()
        return b.contains("api_key_invalid") ||
            b.contains("api key not valid") ||
            b.contains("api key expired") ||
            b.contains("permission_denied") && b.contains("key")
    }

    /** Short human readable error from a Gemini error body, if any. */
    fun errorMessage(body: String): String? {
        return try {
            JSONObject(body).optJSONObject("error")?.optString("message")?.take(200)
        } catch (e: Exception) {
            null
        }
    }
}

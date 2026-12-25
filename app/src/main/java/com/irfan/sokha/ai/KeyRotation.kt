package com.irfan.sokha.ai

import org.json.JSONArray
import org.json.JSONObject

/** One free Gemini API key. All fields except [key] are bookkeeping for rotation. */
data class ApiKey(
    val id: String,
    val key: String,
    val label: String = "",
    val enabled: Boolean = true,
    /** Epoch millis until which this key is skipped after a rate limit. */
    val cooldownUntilMs: Long = 0L,
    /** unknown | ok | rate_limited | invalid */
    val status: String = "unknown",
    /** Ordered live model names that support generateContent; cheap/flash-lite first. */
    val models: List<String> = emptyList(),
    /** Currently chosen model; first of [models] if blank. */
    val model: String = "",
)

/**
 * Pure key rotation logic. No Android dependencies, so it is unit-testable.
 *
 * The app only ever uses Gemini free-tier keys. When one key hits its rate limit (HTTP 429)
 * it gets a cooldown and the next usable key is picked. If every key is cooling down, the
 * caller waits or reports the remaining time. There is no paid fallback.
 */
object KeyRotation {
    const val DEFAULT_COOLDOWN_MS = 65_000L
    const val MIN_COOLDOWN_MS = 5_000L
    const val MAX_COOLDOWN_MS = 600_000L

    /** Picks the next usable key after [currentId] (round robin). Returns null when none is ready. */
    fun pick(keys: List<ApiKey>, currentId: String?, nowMs: Long): ApiKey? {
        val usable = keys.filter { it.enabled && it.key.isNotBlank() }
        if (usable.isEmpty()) return null
        val start = usable.indexOfFirst { it.id == currentId }
        for (i in 1..usable.size) {
            val k = usable[(start + i + usable.size) % usable.size]
            if (k.cooldownUntilMs <= nowMs) return k
        }
        return null
    }

    fun markRateLimited(
        keys: List<ApiKey>,
        id: String,
        nowMs: Long,
        retryAfterMs: Long = DEFAULT_COOLDOWN_MS,
    ): List<ApiKey> {
        val cool = retryAfterMs.coerceIn(MIN_COOLDOWN_MS, MAX_COOLDOWN_MS)
        return keys.map {
            if (it.id == id) it.copy(cooldownUntilMs = nowMs + cool, status = "rate_limited") else it
        }
    }

    fun markInvalid(keys: List<ApiKey>, id: String): List<ApiKey> =
        keys.map { if (it.id == id) it.copy(enabled = false, status = "invalid") else it }

    fun markOk(keys: List<ApiKey>, id: String): List<ApiKey> =
        keys.map { if (it.id == id) it.copy(cooldownUntilMs = 0L, status = "ok") else it }

    /** Earliest time at which some key is usable again, or 0 if one is usable now, or Long.MAX_VALUE. */
    fun earliestAvailableMs(keys: List<ApiKey>, nowMs: Long): Long {
        val usable = keys.filter { it.enabled && it.key.isNotBlank() }
        if (usable.isEmpty()) return Long.MAX_VALUE
        val best = usable.minOf { it.cooldownUntilMs }
        return if (best <= nowMs) 0L else best
    }

    /** Milliseconds to wait before any key can be used. 0 when a key is ready now. */
    fun cooldownWaitMs(keys: List<ApiKey>, nowMs: Long): Long {
        val t = earliestAvailableMs(keys, nowMs)
        if (t == Long.MAX_VALUE) return 0L
        return (t - nowMs).coerceAtLeast(0L)
    }

    /** Parses a Retry-After header (seconds). Falls back to [DEFAULT_COOLDOWN_MS]. */
    fun retryAfterMs(header: String?): Long {
        val secs = header?.trim()?.toLongOrNull() ?: return DEFAULT_COOLDOWN_MS
        return (secs * 1000L).coerceIn(MIN_COOLDOWN_MS, MAX_COOLDOWN_MS)
    }

    fun chosenModel(k: ApiKey): String = k.model.ifBlank { k.models.firstOrNull().orEmpty() }

    fun toJson(keys: List<ApiKey>): String {
        val arr = JSONArray()
        for (k in keys) {
            val modelsArr = JSONArray()
            for (m in k.models) modelsArr.put(m)
            arr.put(
                JSONObject()
                    .put("id", k.id)
                    .put("key", k.key)
                    .put("label", k.label)
                    .put("enabled", k.enabled)
                    .put("cooldownUntilMs", k.cooldownUntilMs)
                    .put("status", k.status)
                    .put("models", modelsArr)
                    .put("model", k.model)
            )
        }
        return arr.toString()
    }

    fun fromJson(json: String?): List<ApiKey> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            val out = ArrayList<ApiKey>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val key = o.optString("key", "").trim()
                if (key.isBlank()) continue
                val modelsArr = o.optJSONArray("models")
                val models = mutableListOf<String>()
                if (modelsArr != null) for (j in 0 until modelsArr.length()) {
                    val m = modelsArr.optString(j, "").trim()
                    if (m.isNotBlank()) models.add(m)
                }
                out.add(
                    ApiKey(
                        id = o.optString("id", "k$i"),
                        key = key,
                        label = o.optString("label", ""),
                        enabled = o.optBoolean("enabled", true),
                        cooldownUntilMs = o.optLong("cooldownUntilMs", 0L),
                        status = o.optString("status", "unknown"),
                        models = models,
                        model = o.optString("model", ""),
                    )
                )
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }
}

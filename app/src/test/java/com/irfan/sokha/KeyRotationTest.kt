package com.irfan.sokha

import com.irfan.sokha.ai.ApiKey
import com.irfan.sokha.ai.KeyRotation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyRotationTest {

    private val k1 = ApiKey(id = "1", key = "AIza-key-one-0000000000")
    private val k2 = ApiKey(id = "2", key = "AIza-key-two-0000000000")
    private val k3 = ApiKey(id = "3", key = "AIza-key-three-00000000")

    @Test
    fun picksFirstUsableKeyWhenNoCurrent() {
        val picked = KeyRotation.pick(listOf(k1, k2), null, 1000L)
        assertEquals("1", picked?.id)
    }

    @Test
    fun rotatesToNextKeyRoundRobin() {
        val keys = listOf(k1, k2, k3)
        assertEquals("2", KeyRotation.pick(keys, "1", 1000L)?.id)
        assertEquals("3", KeyRotation.pick(keys, "2", 1000L)?.id)
        assertEquals("1", KeyRotation.pick(keys, "3", 1000L)?.id)
    }

    @Test
    fun rateLimitedKeyIsSkippedDuringCooldown() {
        val now = 10_000L
        val keys = KeyRotation.markRateLimited(listOf(k1, k2), "1", now, 60_000L)
        assertEquals("rate_limited", keys[0].status)
        assertEquals(now + 60_000L, keys[0].cooldownUntilMs)
        // current is the limited key "1" -> next pick is "2"
        assertEquals("2", KeyRotation.pick(keys, "1", now + 1)?.id)
        // after the cooldown the key can be used again (round robin: after "2" comes "1")
        assertEquals("1", KeyRotation.pick(keys, "2", now + 60_001L)?.id)
    }

    @Test
    fun returnsNullWhenAllKeysAreCoolingDown() {
        val now = 10_000L
        var keys = KeyRotation.markRateLimited(listOf(k1, k2), "1", now, 30_000L)
        keys = KeyRotation.markRateLimited(keys, "2", now, 90_000L)
        assertNull(KeyRotation.pick(keys, "2", now))
        assertEquals(30_000L, KeyRotation.cooldownWaitMs(keys, now))
        // earliest key is ready now after its cooldown passes, even if the other is still limited
        assertEquals("1", KeyRotation.pick(keys, "2", now + 30_000L)?.id)
    }

    @Test
    fun cooldownIsClamped() {
        val now = 10_000L
        val low = KeyRotation.markRateLimited(listOf(k1), "1", now, 1L)
        assertEquals(now + KeyRotation.MIN_COOLDOWN_MS, low[0].cooldownUntilMs)
        val high = KeyRotation.markRateLimited(listOf(k1), "1", now, 99_000_000L)
        assertEquals(now + KeyRotation.MAX_COOLDOWN_MS, high[0].cooldownUntilMs)
    }

    @Test
    fun invalidKeyIsDisabledAndSkipped() {
        val keys = KeyRotation.markInvalid(listOf(k1, k2), "1")
        assertEquals(false, keys[0].enabled)
        assertEquals("invalid", keys[0].status)
        assertEquals("2", KeyRotation.pick(keys, "1", 1000L)?.id)
    }

    @Test
    fun successClearsCooldown() {
        val now = 10_000L
        val limited = KeyRotation.markRateLimited(listOf(k1, k2), "1", now, 60_000L)
        val ok = KeyRotation.markOk(limited, "1")
        assertEquals(0L, ok[0].cooldownUntilMs)
        assertEquals("ok", ok[0].status)
        assertEquals("1", KeyRotation.pick(ok, "2", now)?.id)
    }

    @Test
    fun disabledAndBlankKeysAreIgnored() {
        val disabled = k1.copy(enabled = false)
        val blank = k2.copy(key = "   ")
        assertEquals("3", KeyRotation.pick(listOf(disabled, blank, k3), null, 1000L)?.id)
        assertNull(KeyRotation.pick(listOf(disabled, blank), null, 1000L))
        assertEquals(0L, KeyRotation.cooldownWaitMs(listOf(disabled), 1000L))
    }

    @Test
    fun retryAfterHeaderParsing() {
        assertEquals(45_000L, KeyRotation.retryAfterMs("45"))
        assertEquals(KeyRotation.DEFAULT_COOLDOWN_MS, KeyRotation.retryAfterMs(null))
        assertEquals(KeyRotation.DEFAULT_COOLDOWN_MS, KeyRotation.retryAfterMs("not-a-number"))
        assertEquals(KeyRotation.MAX_COOLDOWN_MS, KeyRotation.retryAfterMs("999999"))
    }

    @Test
    fun jsonRoundTripKeepsAllFields() {
        val original = listOf(
            k1.copy(label = "Phone", status = "ok"),
            k2.copy(enabled = false, cooldownUntilMs = 5555L, status = "rate_limited"),
        )
        val json = KeyRotation.toJson(original)
        val back = KeyRotation.fromJson(json)
        assertEquals(original, back)
        assertTrue(KeyRotation.fromJson("not json").isEmpty())
        assertTrue(KeyRotation.fromJson(null).isEmpty())
    }
}

package com.irfan.sokha

import com.irfan.sokha.ai.GeminiClient
import com.irfan.sokha.ai.HistoryPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryPolicyTest {

    private fun turn(role: String, text: String) = GeminiClient.Turn(role, text)

    @Test
    fun trimKeepsOnlyTheLastSixTurns() {
        val turns = (1..10).map { i -> turn(if (i % 2 == 1) "user" else "model", "msg$i") }
        val out = HistoryPolicy.trim(turns)
        assertEquals(6, out.size)
        assertEquals("msg5", out.first().text)
        assertEquals("msg10", out.last().text)
    }

    @Test
    fun trimStartsAtAUserTurn() {
        // Last 4 of this list are m3, u4, m4, u5: the leading model turn must be dropped.
        val turns = listOf(
            turn("user", "u1"), turn("model", "m1"),
            turn("user", "u2"), turn("model", "m2"),
            turn("user", "u3"), turn("model", "m3"),
            turn("user", "u4"), turn("model", "m4"),
            turn("user", "u5"),
        )
        val out = HistoryPolicy.trim(turns, maxTurns = 4)
        assertEquals(3, out.size)
        assertEquals("user", out.first().role)
        assertEquals("u4", out.first().text)
        assertEquals("u5", out.last().text)
    }

    @Test
    fun trimHandlesEmptyAndShortLists() {
        assertTrue(HistoryPolicy.trim(emptyList()).isEmpty())
        val two = listOf(turn("user", "hi"), turn("model", "hello"))
        assertEquals(two, HistoryPolicy.trim(two))
    }

    @Test
    fun compressMergesConsecutiveSameRoleTurns() {
        val turns = listOf(
            turn("user", "first"),
            turn("user", "second"),
            turn("model", "answer"),
        )
        val out = HistoryPolicy.compress(turns)
        assertEquals(2, out.size)
        assertEquals("first\nsecond", out[0].text)
        assertEquals("answer", out[1].text)
    }

    @Test
    fun compressDropsEmptyAndRepeatedTurns() {
        val turns = listOf(
            turn("user", "hello"),
            turn("user", "   "),
            turn("model", "hi"),
            turn("user", "hello"),
        )
        val out = HistoryPolicy.compress(turns)
        assertEquals(2, out.size)
        assertEquals("hello", out[0].text)
        assertEquals("hi", out[1].text)
    }

    @Test
    fun compressDoesNotDuplicateTextInsideMergedTurn() {
        val turns = listOf(turn("user", "same"), turn("user", "same"))
        val out = HistoryPolicy.compress(turns)
        assertEquals(1, out.size)
        assertEquals("same", out[0].text)
    }

    @Test
    fun everyTurnIsCappedAtTheLimit() {
        val long = "x".repeat(9000)
        val out = HistoryPolicy.compress(listOf(turn("user", long)))
        assertEquals(HistoryPolicy.MAX_CHARS_PER_TURN, out[0].text.length)

        val merged = HistoryPolicy.compress(listOf(turn("user", "a".repeat(3000)), turn("user", "b".repeat(3000))))
        assertEquals(1, merged.size)
        assertEquals(HistoryPolicy.MAX_CHARS_PER_TURN, merged[0].text.length)
    }

    @Test
    fun screenTextIsLimitedTo4000Characters() {
        assertEquals(HistoryPolicy.MAX_SCREEN_CHARS, HistoryPolicy.limitScreen("y".repeat(9000)).length)
        assertEquals("short", HistoryPolicy.limitScreen("short"))
        assertEquals(4000, HistoryPolicy.MAX_SCREEN_CHARS)
    }

    @Test
    fun prepareTrimsThenCompresses() {
        val turns = (1..8).map { i -> turn(if (i % 2 == 1) "user" else "model", "t$i") } +
            listOf(turn("user", "t9"), turn("user", "t10"))
        val out = HistoryPolicy.prepare(turns)
        assertTrue(out.size <= HistoryPolicy.MAX_TURNS)
        assertEquals("user", out.first().role)
        assertEquals("t9\nt10", out.last().text)
    }
}

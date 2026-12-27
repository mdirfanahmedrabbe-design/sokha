package com.irfan.sokha

import com.irfan.sokha.memory.MemoryEntry
import com.irfan.sokha.memory.MemoryPolicy
import com.irfan.sokha.memory.SessionSummary
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryDurableFactTest {
    @Test
    fun durableFactsAreDetected() {
        assertTrue(MemoryPolicy.isDurableFact("আমার নাম রবিন"))
        assertTrue(MemoryPolicy.isDurableFact("My phone number is 01700000000"))
        assertTrue(MemoryPolicy.isDurableFact("প্রতিদিন সকাল ৯টায় খবর পড়ো"))
        assertFalse(MemoryPolicy.isDurableFact("আজ আবহাওয়া কেমন"))
        assertFalse(MemoryPolicy.isDurableFact("আমার নাম কী"))
    }

    @Test
    fun memoryDigestIncludesFactsAndOutcomes() {
        val items = listOf(MemoryEntry("1", "আমার নাম রবিন", updatedAtMs = 1))
        val sessions = listOf(SessionSummary("s1", "user: খবর পড়ো | sokha: পড়েছি", 2))
        val lines = MemoryPolicy.memoryDigest(items, sessions, "আমার নাম কী", false)
        assertTrue(lines.any { it.contains("রবিন") })
        assertTrue(lines.any { it.contains("Task outcome") })
    }
}
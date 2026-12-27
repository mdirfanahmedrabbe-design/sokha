package com.irfan.sokha

import com.irfan.sokha.agent.AgentSummaryCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AgentSummaryCacheHitMissTest {

    @Test
    fun missReturnsNull() {
        val cache = AgentSummaryCache(4)
        assertNull(cache.get("missing"))
    }

    @Test
    fun hitReturnsValue() {
        val cache = AgentSummaryCache(4)
        cache.put("k", "v")
        assertEquals("v", cache.get("k"))
    }
}

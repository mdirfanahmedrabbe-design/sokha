package com.irfan.sokha

import com.irfan.sokha.agent.AgentSummaryCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentSummaryCacheTest {

    @Test
    fun defaultCapacityIs40() {
        val cache = AgentSummaryCache()
        for (i in 0 until 40) cache.put("k$i", "v$i")
        assertEquals(40, cache.size())
    }

    @Test
    fun evictsLruWhenOverCapacity() {
        val cache = AgentSummaryCache(3)
        cache.put("a", "1")
        cache.put("b", "2")
        cache.put("c", "3")
        assertEquals(3, cache.size())
        assertEquals("1", cache.get("a"))
        cache.put("d", "4")
        assertEquals(3, cache.size())
        assertNull(cache.get("b"))
        assertEquals("1", cache.get("a"))
        assertEquals("3", cache.get("c"))
        assertEquals("4", cache.get("d"))
    }

    @Test
    fun getUpdatesRecency() {
        val cache = AgentSummaryCache(2)
        cache.put("a", "1")
        cache.put("b", "2")
        cache.get("a")
        cache.put("c", "3")
        assertNull(cache.get("b"))
        assertEquals("1", cache.get("a"))
        assertEquals("3", cache.get("c"))
    }

    @Test
    fun putExistingKeyUpdatesValue() {
        val cache = AgentSummaryCache(3)
        cache.put("a", "1")
        cache.put("a", "updated")
        assertEquals("updated", cache.get("a"))
        assertEquals(1, cache.size())
    }

    @Test
    fun blankKeyIsIgnored() {
        val cache = AgentSummaryCache(3)
        cache.put("", "value")
        cache.put("   ", "value2")
        assertEquals(0, cache.size())
    }

    @Test
    fun clearRemovesAll() {
        val cache = AgentSummaryCache(3)
        cache.put("a", "1")
        cache.put("b", "2")
        cache.clear()
        assertEquals(0, cache.size())
        assertNull(cache.get("a"))
    }

    @Test
    fun containsWorks() {
        val cache = AgentSummaryCache(3)
        cache.put("a", "1")
        assertTrue(cache.contains("a"))
        assertFalse(cache.contains("missing"))
    }

    @Test
    fun keysReturnsAllKeys() {
        val cache = AgentSummaryCache(3)
        cache.put("a", "1")
        cache.put("b", "2")
        val keys = cache.keys()
        assertTrue(keys.contains("a"))
        assertTrue(keys.contains("b"))
        assertEquals(2, keys.size)
    }

    @Test
    fun evictsAtCapacity40() {
        val cache = AgentSummaryCache(40)
        for (i in 0 until 45) cache.put("key$i", "val$i")
        assertEquals(40, cache.size())
        for (i in 0 until 5) assertNull(cache.get("key$i"))
        for (i in 5 until 45) assertEquals("val$i", cache.get("key$i"))
    }
}
package com.irfan.sokha

import com.irfan.sokha.agent.AgentCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentCatalogTest {
    @Test
    fun catalogHasExactly1000UniqueValidAgents() {
        val agents = AgentCatalog.all()
        assertEquals(1000, agents.size)
        assertEquals(1000, agents.map { it.id }.distinct().size)
        assertEquals(1000, agents.map { it.key }.distinct().size)
        agents.forEach { a ->
            assertTrue(a.id.isNotBlank())
            assertTrue(a.nameBn.isNotBlank())
            assertTrue(a.key.isNotBlank())
            assertTrue(a.category.isNotBlank())
            assertTrue(a.descriptionBn.isNotBlank())
            assertTrue(a.skillTags.isNotEmpty())
            assertTrue(a.allowedTools.isNotEmpty())
            assertTrue(a.permissionLevel in 1..3)
            assertTrue(a.memoryScope.isNotBlank())
            assertTrue(a.rolePrompt.isNotBlank())
        }
    }

    @Test
    fun selectionPrefersMatchingCategory() {
        val selected = AgentCatalog.select("স্বাস্থ্য পরামর্শ", 4)
        assertTrue(selected.isNotEmpty())
        assertTrue(selected.any { it.category == "স্বাস্থ্য" })
    }

    @Test
    fun disabledAgentIsNotSelected() {
        val before = AgentCatalog.select("সাধারণ", 3).map { it.id }
        val target = before.first()
        AgentCatalog.setEnabled(target, false)
        val after = AgentCatalog.select("সাধারণ", 3).map { it.id }
        assertTrue(target !in after)
        AgentCatalog.setEnabled(target, true)
    }

    @Test
    fun searchReturnsMatches() {
        val result = AgentCatalog.search("কোডিং")
        assertTrue(result.isNotEmpty())
        assertTrue(result.all { it.category == "কোডিং" || it.nameBn.contains("কোডিং") })
    }
}
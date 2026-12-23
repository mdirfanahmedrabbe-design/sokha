package com.irfan.sokha

import com.irfan.sokha.ai.PromptBuilder
import com.irfan.sokha.instructions.InstructionPolicy
import com.irfan.sokha.instructions.StandingRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptRulesTest {

    @Test
    fun defaultRulesExistAndStartSwitchedOff() {
        assertTrue(InstructionPolicy.DEFAULT_RULES.size >= 3)
        assertTrue(InstructionPolicy.DEFAULT_RULES.any { it.text == "সবসময় বাংলায় উত্তর দাও" })
        assertTrue(InstructionPolicy.DEFAULT_RULES.any { it.text == "কিছু পাঠানোর আগে আমার কাছে জিজ্ঞেস করো" })
        assertTrue(InstructionPolicy.DEFAULT_RULES.any { it.text == "টাকা নিয়ে কথা বললে থামো" })
        assertTrue(InstructionPolicy.activeTexts(InstructionPolicy.DEFAULT_RULES).isEmpty())
    }

    @Test
    fun onlyEnabledRulesAreActive() {
        val rules = listOf(
            StandingRule("1", "সবসময় বাংলায় উত্তর দাও", enabled = true),
            StandingRule("2", "কিছু পাঠানোর আগে আমার কাছে জিজ্ঞেস করো", enabled = false),
            StandingRule("3", "টাকা নিয়ে কথা বললে থামো", enabled = true),
        )
        val active = InstructionPolicy.activeTexts(rules)
        assertEquals(listOf("সবসময় বাংলায় উত্তর দাও", "টাকা নিয়ে কথা বললে থামো"), active)
    }

    @Test
    fun activeRulesGoIntoNormalSystemPrompt() {
        val rules = InstructionPolicy.activeTexts(
            listOf(
                StandingRule("1", "সবসময় বাংলায় উত্তর দাও", enabled = true),
                StandingRule("2", "টাকা নিয়ে কথা বললে থামো", enabled = false),
            )
        )
        val prompt = PromptBuilder.systemPrompt("bn", screenshotEnabled = false, lightMode = false, rules = rules, memories = listOf("আমার বোনের নাম রিতা"))
        assertTrue(prompt.contains("STANDING INSTRUCTIONS FROM THE USER"))
        assertTrue(prompt.contains("সবসময় বাংলায় উত্তর দাও"))
        assertFalse(prompt.contains("টাকা নিয়ে কথা বললে থামো"))
        assertTrue(prompt.contains("REMEMBERED FACTS ABOUT THE USER"))
        assertTrue(prompt.contains("আমার বোনের নাম রিতা"))
    }

    @Test
    fun activeRulesAlsoGoIntoLightModePrompt() {
        val rule = "কিছু পাঠানোর আগে আমার কাছে জিজ্ঞেস করো"
        val prompt = PromptBuilder.systemPrompt("bn", screenshotEnabled = false, lightMode = true, rules = listOf(rule), memories = listOf("আমার বোনের নাম রিতা"))
        assertTrue(prompt.contains(rule))
        assertTrue(prompt.contains("আমার বোনের নাম রিতা"))
        // Light prompt stays short even with extras.
        assertTrue(prompt.length < 4000)
    }

    @Test
    fun lightModeMemorySectionIsCappedAround800Chars() {
        val base = PromptBuilder.systemPrompt("bn", screenshotEnabled = false, lightMode = true)
        val memories = (1..40).map { "মেমরি $it " + "ক".repeat(90) }
        val withMemories = PromptBuilder.systemPrompt("bn", screenshotEnabled = false, lightMode = true, memories = memories)
        val added = withMemories.length - base.length
        assertTrue("Added $added chars", added <= PromptBuilder.MAX_MEMORY_CHARS_LIGHT + 120)
        assertTrue(added > 100)
        assertTrue(withMemories.contains("মেমরি 1"))
        assertFalse(withMemories.contains("মেমরি 40"))
    }

    @Test
    fun noExtraSectionWhenNoRulesOrMemories() {
        val prompt = PromptBuilder.systemPrompt("en", screenshotEnabled = false, lightMode = false)
        assertFalse(prompt.contains("STANDING INSTRUCTIONS FROM THE USER"))
        assertFalse(prompt.contains("REMEMBERED FACTS ABOUT THE USER"))
        assertTrue(prompt.contains("ONE JSON object"))
    }
}

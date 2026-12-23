package com.irfan.sokha

import com.irfan.sokha.macro.MacroPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MacroPolicyTest {
    @Test
    fun canRunBlocked() {
        assertEquals(false, MacroPolicy.canRun("com.example", { false }))
    }
    @Test
    fun canRunAllowed() {
        assertEquals(true, MacroPolicy.canRun("com.example", { true }))
    }
    @Test
    fun stepMatches() {
        val step = MacroPolicy.Step("tap_text", "Trim")
        assertTrue(MacroPolicy.stepMatches(step, "Trim video"))
    }
}

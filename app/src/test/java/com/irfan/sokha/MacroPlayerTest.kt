package com.irfan.sokha

import com.irfan.sokha.macro.MacroPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MacroPlayerTest {
    @Test
    fun sensitivePost() {
        assertTrue(MacroPolicy.isSensitive("post"))
        assertTrue(MacroPolicy.isSensitive("Delete"))
        assertFalse(MacroPolicy.isSensitive("Trim"))
    }
}

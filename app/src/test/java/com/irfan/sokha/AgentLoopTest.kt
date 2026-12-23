package com.irfan.sokha

import com.irfan.sokha.assistant.AgentLoopPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentLoopTest {

    @Test
    fun maxFiveSteps() {
        assertEquals(5, AgentLoopPolicy.MAX_STEPS)
    }

    @Test
    fun progressLabelIsBengaliByDefault() {
        assertEquals("ধাপ ১/৫", AgentLoopPolicy.progressLabel(1, "bn"))
        assertEquals("ধাপ ৩/৫", AgentLoopPolicy.progressLabel(3, "bn"))
        assertEquals("ধাপ ৫/৫", AgentLoopPolicy.progressLabel(9, "bn"))
        assertEquals("Step 2/5", AgentLoopPolicy.progressLabel(2, "en"))
    }

    @Test
    fun stuckAfterTwoUnchangedSteps() {
        assertFalse(AgentLoopPolicy.isStuck(0))
        assertFalse(AgentLoopPolicy.isStuck(1))
        assertTrue(AgentLoopPolicy.isStuck(2))
        assertTrue(AgentLoopPolicy.isStuck(5))
    }

    @Test
    fun stuckMessageExplainsFailure() {
        assertTrue(AgentLoopPolicy.stuckMessage("bn").contains("পারিনি"))
        assertTrue(AgentLoopPolicy.stuckMessage("en").contains("could not finish"))
    }
}

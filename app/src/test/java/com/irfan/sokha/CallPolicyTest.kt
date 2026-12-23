package com.irfan.sokha

import com.irfan.sokha.call.CallPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CallPolicyTest {
    @Test
    fun stateTransitions() {
        var s = CallPolicy.State.IDLE
        s = CallPolicy.nextState(s, "dial")
        assertEquals(CallPolicy.State.DIALING, s)
        s = CallPolicy.nextState(s, "connected")
        assertEquals(CallPolicy.State.IN_CALL, s)
        s = CallPolicy.nextState(s, "ended")
        assertEquals(CallPolicy.State.ENDED, s)
    }
    @Test
    fun canTakeNote() {
        assertTrue(CallPolicy.canTakeNote(CallPolicy.State.IN_CALL))
    }
    @Test
    fun noteLine() {
        assertEquals("কল নোট: মা — মিটিং", CallPolicy.noteLine("মা", "মিটিং"))
    }
}

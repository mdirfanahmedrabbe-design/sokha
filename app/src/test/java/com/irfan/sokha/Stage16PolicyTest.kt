package com.irfan.sokha

import com.irfan.sokha.battery.BatteryCarePolicy
import com.irfan.sokha.overlay.TouchGuardPolicy
import com.irfan.sokha.overlay.WorkOverlayPolicy
import com.irfan.sokha.overlay.WorkOverlayState
import com.irfan.sokha.task.TaskHistoryPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage16PolicyTest {
    @Test
    fun overlayStateMachine() {
        var s = WorkOverlayPolicy.startJob()
        assertEquals(WorkOverlayState.BLOCKED, s)
        s = WorkOverlayPolicy.handOver(s)
        assertEquals(WorkOverlayState.HANDED_OVER, s)
        s = WorkOverlayPolicy.resume(s)
        assertEquals(WorkOverlayState.BLOCKED, s)
        s = WorkOverlayPolicy.pause(s)
        assertEquals(WorkOverlayState.PAUSED, s)
        s = WorkOverlayPolicy.emergencyStop(s)
        assertEquals(WorkOverlayState.CLOSED, s)
    }

    @Test
    fun touchDecision() {
        assertTrue(TouchGuardPolicy.shouldConsumeTouch(true, false, false))
        assertFalse(TouchGuardPolicy.shouldConsumeTouch(true, true, false))
        assertFalse(TouchGuardPolicy.shouldConsumeTouch(true, false, true))
        assertFalse(TouchGuardPolicy.shouldConsumeTouch(false, false, false))
    }

    @Test
    fun emergencyStopCloses() {
        val s = WorkOverlayPolicy.emergencyStop(WorkOverlayState.BLOCKED)
        assertTrue(WorkOverlayPolicy.isClosed(s))
    }

    @Test
    fun taskHistoryRecord() {
        val r = TaskHistoryPolicy.Record("1", "goal", listOf("a", "b"), "done", 5000, false)
        val json = TaskHistoryPolicy.toJson(listOf(r))
        val parsed = TaskHistoryPolicy.fromJson(json)
        assertEquals(1, parsed.size)
        assertEquals("goal", parsed[0].goal)
        assertTrue(TaskHistoryPolicy.formatReport(parsed[0]).contains("goal"))
    }

    @Test
    fun batteryPauseIntegration() {
        assertTrue(BatteryCarePolicy.shouldPauseHeavyWork(15, false))
        assertFalse(BatteryCarePolicy.shouldPauseHeavyWork(50, false))
    }
}
package com.irfan.sokha

import com.irfan.sokha.assistant.TaskStep
import com.irfan.sokha.assistant.TaskRunnerPolicy
import com.irfan.sokha.assistant.VisionPolicy
import com.irfan.sokha.assistant.WakeWordPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage14PolicyTest {

    @Test
    fun screenshotSize() {
        val s = VisionPolicy.screenshotSize(1080, 1920)
        assertEquals(720, s.width)
        assertTrue(s.height < 1920)
        assertEquals(60, VisionPolicy.JPEG_QUALITY)
    }

    @Test
    fun wakePhrase() {
        assertTrue(WakeWordPolicy.isWakePhrase("সখা"))
        assertTrue(WakeWordPolicy.isWakePhrase("সখা,"))
        assertTrue(WakeWordPolicy.isWakePhrase("sokha"))
        assertFalse(WakeWordPolicy.isWakePhrase("hello"))
    }

    @Test
    fun parsePlan() {
        val raw = """{"steps":[{"action":"openApp","arg":"settings"},{"action":"tapText","arg":"Wi-Fi"}]}"""
        val steps = TaskRunnerPolicy.parsePlan(raw)
        assertEquals(2, steps.size)
        assertEquals("openapp", TaskRunnerPolicy.actionName(steps[0].action))
        assertTrue(TaskRunnerPolicy.validateStep(steps[0]))
    }

    @Test
    fun invalidAction() {
        val step = TaskStep("deleteEverything", "x")
        assertFalse(TaskRunnerPolicy.validateStep(step))
    }

    @Test
    fun retryAndAbort() {
        assertTrue(TaskRunnerPolicy.shouldRetry(0))
        assertTrue(TaskRunnerPolicy.shouldRetry(1))
        assertFalse(TaskRunnerPolicy.shouldRetry(2))
        assertTrue(TaskRunnerPolicy.shouldAbort("পাঠাও 500 টাকা"))
        assertTrue(TaskRunnerPolicy.moneyOrSendOrPassword("password"))
        assertFalse(TaskRunnerPolicy.shouldAbort("সেটিংস খোলো"))
    }

    @Test
    fun report() {
        val r = TaskRunnerPolicy.report(listOf("a"), listOf("a"), emptyList(), "lesson")
        assertTrue(r.contains("করা হয়েছে"))
        assertTrue(r.contains("শিক্ষা"))
    }
}

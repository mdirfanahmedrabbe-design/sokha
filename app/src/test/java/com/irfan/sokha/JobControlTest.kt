package com.irfan.sokha

import com.irfan.sokha.job.JobControl
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class JobControlTest {
    @Test
    fun initialStateInactive() {
        JobControl.end()
        assertFalse(JobControl.isActive())
        assertFalse(JobControl.isPaused())
        assertFalse(JobControl.isStopped())
        assertFalse(JobControl.isFastMode())
        assertFalse(JobControl.isHandedOver())
    }

    @Test
    fun resetActivates() {
        JobControl.reset()
        assertTrue(JobControl.isActive())
        assertFalse(JobControl.isPaused())
        assertFalse(JobControl.isStopped())
    }

    @Test
    fun pauseResume() {
        JobControl.reset()
        JobControl.pause()
        assertTrue(JobControl.isPaused())
        JobControl.resume()
        assertFalse(JobControl.isPaused())
    }

    @Test
    fun stopSetsStopped() {
        JobControl.reset()
        JobControl.stop()
        assertTrue(JobControl.isStopped())
    }

    @Test
    fun handOverPausesAndSetsHandedOver() {
        JobControl.reset()
        JobControl.handOver()
        assertTrue(JobControl.isPaused())
        assertTrue(JobControl.isHandedOver())
    }

    @Test
    fun fastModeToggle() {
        JobControl.reset()
        JobControl.setFastMode(true)
        assertTrue(JobControl.isFastMode())
        JobControl.setFastMode(false)
        assertFalse(JobControl.isFastMode())
    }

    @Test
    fun dropCurrentStepConsumes() {
        JobControl.reset()
        JobControl.dropCurrentStep()
        assertTrue(JobControl.consumeDrop())
        assertFalse(JobControl.consumeDrop())
    }

    @Test
    fun waitIfPausedResumes() {
        JobControl.reset()
        JobControl.pause()
        Thread {
            Thread.sleep(100)
            JobControl.resume()
        }.start()
        runBlocking { JobControl.waitIfPaused() }
        assertFalse(JobControl.isPaused())
    }

    @Test
    fun endClearsState() {
        JobControl.reset()
        JobControl.pause()
        JobControl.end()
        assertFalse(JobControl.isActive())
        assertFalse(JobControl.isPaused())
    }
}

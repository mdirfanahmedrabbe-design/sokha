package com.irfan.sokha

import com.irfan.sokha.video.VideoEditPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoEditPolicyTest {
    @Test
    fun trimClamp() {
        assertEquals(10L to 20L, VideoEditPolicy.clampTrim(10, 20, 100))
    }
    @Test
    fun trimClampOutOfBounds() {
        assertEquals(0L to 100L, VideoEditPolicy.clampTrim(-5, 200, 100))
    }
    @Test
    fun speedFactor() {
        assertEquals(0.5f, VideoEditPolicy.speedFactor("0.5x"))
        assertEquals(2f, VideoEditPolicy.speedFactor("2x"))
        assertEquals(1f, VideoEditPolicy.speedFactor("x"))
    }
    @Test
    fun tracksMute() {
        assertEquals(listOf("video"), VideoEditPolicy.tracksToKeep(true, true, true))
        assertEquals(listOf("video", "audio"), VideoEditPolicy.tracksToKeep(true, true, false))
    }
}

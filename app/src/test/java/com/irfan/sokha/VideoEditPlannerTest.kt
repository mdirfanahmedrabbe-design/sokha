package com.irfan.sokha

import com.irfan.sokha.video.VideoEditPlanner
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoEditPlannerTest {
    @Test
    fun genericEditAsksQuestion() {
        val p = VideoEditPlanner.plan("ভিডিও এডিট করো")
        assertNotNull(p)
        assertTrue(p!!.needsQuestion)
    }
    @Test
    fun trimWithTimes() {
        val p = VideoEditPlanner.plan("এই ভিডিও ৫ থেকে ৩০ সেকেন্ড কাটো")
        assertNotNull(p)
        assertEquals(1, p!!.ops.size)
    }
    @Test
    fun mute() {
        val p = VideoEditPlanner.plan("শব্দ বন্ধ করো")
        assertNotNull(p)
        assertTrue(p!!.ops.any { it.toString().contains("Mute") })
    }
    @Test
    fun compress() {
        val p = VideoEditPlanner.plan("whatsapp এর জন্য ছোট করো")
        assertNotNull(p)
    }
    @Test
    fun nonEditReturnsNull() {
        assertNull(VideoEditPlanner.plan("hello world"))
    }
    @Test
    fun aspectCrop() {
        val p = VideoEditPlanner.plan("9:16 ক্রপ করো")
        assertNotNull(p)
    }
}
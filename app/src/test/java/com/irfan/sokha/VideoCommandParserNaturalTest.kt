package com.irfan.sokha

import com.irfan.sokha.video.VideoCommandParser
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoCommandParserNaturalTest {
    @Test
    fun naturalTrim() { assertNotNull(VideoCommandParser.parsePlan("শুরুটা কেটে দাও")) }
    @Test
    fun naturalMute() { assertNotNull(VideoCommandParser.parsePlan("শব্দ বন্ধ করো")) }
    @Test
    fun isEdit() { assertTrue(VideoCommandParser.isEdit("ভিডিও এডিট করো")) }
    @Test
    fun unknownStillNull() { assertNull(VideoCommandParser.parse("hello world")) }
}
package com.irfan.sokha

import com.irfan.sokha.video.VideoCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoCommandParserTest {
    @Test
    fun trimBengali() { assertEquals("trim", VideoCommandParser.parse("ভিডিও কাটো")) }
    @Test
    fun muteEnglish() { assertEquals("mute", VideoCommandParser.parse("mute audio")) }
    @Test
    fun extractBengali() { assertEquals("extract", VideoCommandParser.parse("অডিও বের করো")) }
    @Test
    fun speedUp() { assertEquals("speed2x", VideoCommandParser.parse("স্পিড বাড়াও")) }
    @Test
    fun slow() { assertEquals("speed0.5x", VideoCommandParser.parse("স্লো করো")) }
    @Test
    fun rotate() { assertEquals("rotate", VideoCommandParser.parse("ঘোরাও")) }
    @Test
    fun voiceover() { assertEquals("voiceover", VideoCommandParser.parse("ভয়েসওভার দাও")) }
    @Test
    fun unknown() { assertNull(VideoCommandParser.parse("hello world")) }
}

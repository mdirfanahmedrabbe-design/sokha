package com.irfan.sokha

import com.irfan.sokha.voice.Emotion
import com.irfan.sokha.voice.EmotionPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class EmotionToTtsTest {
    @Test
    fun happyDetected() {
        assertEquals(Emotion.HAPPY, EmotionPolicy.detect("আজ খুব ভালো লাগছে, ধন্যবাদ"))
    }

    @Test
    fun sadSlower() {
        val style = EmotionPolicy.style(Emotion.SAD)
        assertEquals(true, style.speechRate < 1f)
    }

    @Test
    fun urgentDetected() {
        assertEquals(Emotion.URGENT, EmotionPolicy.detect("জরুরি! এখনই দেখুন"))
    }
}
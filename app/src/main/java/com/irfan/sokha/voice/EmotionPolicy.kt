package com.irfan.sokha.voice

enum class Emotion { HAPPY, SAD, ANGRY, EXCITED, CALM, URGENT }

data class TtsStyle(val speechRate: Float, val pitch: Float, val pauseMs: Int)

object EmotionPolicy {
    private val happy = listOf("খুশি", "ধন্যবাদ", "ভালো", "সুন্দর", "happy", "great", "thanks", "yay", "জয়")
    private val sad = listOf("দুঃখ", "কষ্ট", "sorry", "sad", "ভুল", "ব্যর্থ", "পারিনি")
    private val angry = listOf("রাগ", "angry", "বিরক্ত", "খারাপ", "জ্বালা")
    private val excited = listOf("ওয়াও", "wow", "অসাধারণ", "চমৎকার", "excited", "জয়", "সফল")
    private val urgent = listOf("জরুরি", "urgent", "এখন", "now", "দ্রুত", "তাড়াতাড়ি", "alert", "সাবধান")

    fun detect(text: String): Emotion {
        val s = text.lowercase()
        if (urgent.any { s.contains(it) } || text.contains("!") && text.count { it == '!' } >= 2) return Emotion.URGENT
        if (excited.any { s.contains(it) } || text.contains("!!")) return Emotion.EXCITED
        if (angry.any { s.contains(it) }) return Emotion.ANGRY
        if (sad.any { s.contains(it) }) return Emotion.SAD
        if (happy.any { s.contains(it) }) return Emotion.HAPPY
        return Emotion.CALM
    }

    fun style(emotion: Emotion): TtsStyle = when (emotion) {
        Emotion.HAPPY -> TtsStyle(1.08f, 1.12f, 120)
        Emotion.SAD -> TtsStyle(0.82f, 0.9f, 320)
        Emotion.ANGRY -> TtsStyle(1.05f, 0.95f, 80)
        Emotion.EXCITED -> TtsStyle(1.18f, 1.18f, 60)
        Emotion.CALM -> TtsStyle(0.95f, 1.0f, 200)
        Emotion.URGENT -> TtsStyle(1.12f, 1.05f, 40)
    }
}
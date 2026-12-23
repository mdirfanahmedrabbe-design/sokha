package com.irfan.sokha.video

object VideoCommandParser {
    fun parse(raw: String): String? {
        val s = raw.lowercase()
        return when {
            s.contains("কাটো") || s.contains("trim") || s.contains("cut") -> "trim"
            s.contains("শব্দ বন্ধ") || s.contains("mute") || s.contains("silent") -> "mute"
            s.contains("অডিও বের") || s.contains("extract") || s.contains("audio out") -> "extract"
            s.contains("স্পিড বাড়াও") || s.contains("speed up") || s.contains("2x") -> "speed2x"
            s.contains("স্লো") || s.contains("slow") || s.contains("0.5") -> "speed0.5x"
            s.contains("ঘোরাও") || s.contains("rotate") -> "rotate"
            s.contains("ভয়েসওভার") || s.contains("voiceover") || s.contains("voice over") -> "voiceover"
            else -> null
        }
    }
}

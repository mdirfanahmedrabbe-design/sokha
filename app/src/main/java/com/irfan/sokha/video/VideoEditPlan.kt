package com.irfan.sokha.video

data class VideoEditPlan(
    val ops: List<EditOp> = emptyList(),
    val summary: String = "",
    val question: String? = null,
    val defaultAnswer: String? = null,
) {
    val needsQuestion: Boolean get() = question != null
    val isEmpty: Boolean get() = ops.isEmpty() && question == null
}

sealed class EditOp {
    data class Trim(val startMs: Long, val endMs: Long) : EditOp()
    data class Cut(val startMs: Long, val endMs: Long) : EditOp()
    object Join : EditOp()
    object Mute : EditOp()
    data class ReplaceAudio(val sourceUri: String? = null) : EditOp()
    data class AddMusic(val volume: Float = 0.3f) : EditOp()
    data class Speed(val factor: Float) : EditOp()
    data class Rotate(val degrees: Int) : EditOp()
    data class Crop(val aspect: String) : EditOp()
    data class Subtitles(val text: String, val burnIn: Boolean = true) : EditOp()
    data class Voiceover(val text: String) : EditOp()
    object ExtractAudio : EditOp()
    data class Compress(val targetBytes: Long = 16L * 1024 * 1024) : EditOp()
    data class Fade(val inMs: Long = 500, val outMs: Long = 500) : EditOp()
    object Undo : EditOp()
}

object VideoAspects {
    val PORTRAIT = "9:16"
    val SQUARE = "1:1"
    val LANDSCAPE = "16:9"
    fun parse(s: String): String? {
        val l = s.lowercase()
        return when {
            l.contains("9:16") || l.contains("9x16") || l.contains("portrait") || l.contains("reels") || l.contains("shorts") || l.contains("টিকটক") || l.contains("রিলস") -> PORTRAIT
            l.contains("1:1") || l.contains("square") || l.contains("স্কয়ার") -> SQUARE
            l.contains("16:9") || l.contains("16x9") || l.contains("landscape") || l.contains("ইউটিউব") -> LANDSCAPE
            else -> null
        }
    }
}
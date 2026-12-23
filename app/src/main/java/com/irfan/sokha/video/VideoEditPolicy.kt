package com.irfan.sokha.video

/** Pure math helpers for the light video editor. No Android dependencies. */
object VideoEditPolicy {
    /** Clamp a trim range to [0, durationMs]; ensure start < end. */
    fun clampTrim(startMs: Long, endMs: Long, durationMs: Long): Pair<Long, Long> {
        val s = startMs.coerceIn(0L, durationMs)
        val e = endMs.coerceIn(0L, durationMs)
        return if (e <= s) (s to (s + 1).coerceAtMost(durationMs)) else (s to e)
    }

    /** Convert a speed label to a factor. */
    fun speedFactor(label: String): Float = when (label.trim()) {
        "0.5", "0.5x", "half" -> 0.5f
        "2", "2x", "double" -> 2f
        else -> 1f
    }

    /** Decide which tracks to keep when muxing. */
    fun tracksToKeep(hasVideo: Boolean, hasAudio: Boolean, muteAudio: Boolean): List<String> {
        val list = mutableListOf<String>()
        if (hasVideo) list.add("video")
        if (hasAudio && !muteAudio) list.add("audio")
        return list
    }

    /** Output file name for a trimmed export. */
    fun outputName(base: String, suffix: String): String =
        base.substringBeforeLast('.') + "_" + suffix + ".mp4"
}

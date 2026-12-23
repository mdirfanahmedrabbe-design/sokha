package com.irfan.sokha.video

object VideoCommandParser {
    /** Backwards-compatible keyword command. Returns a short command token or null. */
    fun parse(raw: String): String? {
        val s = raw.lowercase()
        // Legacy keyword detection first (keeps existing behavior/tests).
        val legacy = when {
            s.contains("কাটো") || s.contains("trim") || s.contains("cut") -> "trim"
            s.contains("শব্দ বন্ধ") || s.contains("mute") || s.contains("silent") -> "mute"
            s.contains("অডিও বের") || s.contains("extract") || s.contains("audio out") -> "extract"
            s.contains("স্পিড বাড়াও") || s.contains("speed up") || s.contains("2x") -> "speed2x"
            s.contains("স্লো") || s.contains("slow") || s.contains("0.5") -> "speed0.5x"
            s.contains("ঘোরাও") || s.contains("rotate") -> "rotate"
            s.contains("ভয়েসওভার") || s.contains("voiceover") || s.contains("voice over") -> "voiceover"
            else -> null
        }
        if (legacy != null) return legacy
        val plan = VideoEditPlanner.plan(raw)
        if (plan == null) return null
        // Map a plan to its primary command token for legacy callers.
        val first = plan.ops.firstOrNull()
        return when (first) {
            is EditOp.Trim -> "trim"
            is EditOp.Cut -> "cut"
            is EditOp.Mute -> "mute"
            is EditOp.Speed -> if (first.factor >= 2f) "speed2x" else "speed0.5x"
            is EditOp.Rotate -> "rotate"
            is EditOp.ExtractAudio -> "extract"
            is EditOp.Voiceover -> "voiceover"
            is EditOp.Subtitles -> "subtitle"
            is EditOp.Crop -> "crop"
            is EditOp.AddMusic -> "bgm"
            is EditOp.Compress -> "compress"
            is EditOp.Fade -> "fade"
            is EditOp.Join -> "join"
            else -> "edit"
        }
    }

    /** Detailed plan for hands-off editing. */
    fun parsePlan(raw: String): VideoEditPlan? = VideoEditPlanner.plan(raw)

    /** True if the text is a video edit instruction. */
    fun isEdit(raw: String): Boolean = VideoEditPlanner.plan(raw) != null
}
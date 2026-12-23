package com.irfan.sokha.ai

/**
 * Pure rules for what is sent to Gemini: short history, capped screen text,
 * and merged consecutive turns. No Android imports, so it is unit tested.
 */
object HistoryPolicy {
    /** Number of entries kept (user + model). 6 = last 3 exchanges. */
    const val MAX_TURNS = 6

    /** Maximum characters in one turn (screen snapshot + question). */
    const val MAX_CHARS_PER_TURN = 4000

    /** Maximum characters of screen text sent per turn. */
    const val MAX_SCREEN_CHARS = 4000

    fun limitScreen(text: String, max: Int = MAX_SCREEN_CHARS): String =
        if (text.length <= max) text else text.take(max)

    fun limitTurn(text: String, max: Int = MAX_CHARS_PER_TURN): String =
        if (text.length <= max) text else text.take(max)

    /**
     * Keeps only the last [maxTurns] entries. Drops leading "model" entries so the
     * history starts with a "user" turn (Gemini expects a user turn first).
     */
    fun trim(turns: List<GeminiClient.Turn>, maxTurns: Int = MAX_TURNS): List<GeminiClient.Turn> {
        if (turns.isEmpty()) return emptyList()
        val out = turns.takeLast(maxTurns.coerceAtLeast(1)).toMutableList()
        while (out.size > 1 && out.first().role != "user") out.removeAt(0)
        return out
    }

    /**
     * Merges consecutive turns with the same role, removes empty or repeated text,
     * and caps every turn at [maxChars] characters.
     */
    fun compress(turns: List<GeminiClient.Turn>, maxChars: Int = MAX_CHARS_PER_TURN): List<GeminiClient.Turn> {
        val out = ArrayList<GeminiClient.Turn>(turns.size)
        for (t in turns) {
            val text = t.text.trim()
            if (text.isEmpty()) continue
            val last = out.lastOrNull()
            if (last == null) {
                out.add(GeminiClient.Turn(t.role, limitTurn(text, maxChars)))
            } else if (last.role == t.role) {
                // Same role twice in a row (for example two screen updates): merge into one turn.
                if (last.text.contains(text)) continue
                val merged = limitTurn(last.text + "\n" + text, maxChars)
                out[out.size - 1] = GeminiClient.Turn(last.role, merged)
            } else {
                // Different role: skip an exact repeat of an earlier turn with the same role.
                if (out.any { it.role == t.role && it.text == limitTurn(text, maxChars) }) continue
                out.add(GeminiClient.Turn(t.role, limitTurn(text, maxChars)))
            }
        }
        return out
    }

    /** Trim + compress in one call. */
    fun prepare(turns: List<GeminiClient.Turn>, maxTurns: Int = MAX_TURNS, maxChars: Int = MAX_CHARS_PER_TURN): List<GeminiClient.Turn> =
        compress(trim(turns, maxTurns), maxChars)
}

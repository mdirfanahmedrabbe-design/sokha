package com.irfan.sokha.ui

import androidx.compose.runtime.saveable.mapSaver
import com.irfan.sokha.assistant.Phase

val ChatInputStateSaver = mapSaver(
    save = { mapOf("text" to it.text, "edited" to it.manuallyEdited) },
    restore = { ChatInputState(it["text"] as String, it["edited"] as Boolean) },
)

/**
 * Pure, testable holder for the chat input text.
 *
 * The text is never replaced by a recomposition, a config change, an IME
 * composition event, or a streaming/state update. It changes only when the user
 * types, when a (non-clobbering) speech partial is shown in an empty box, or
 * when a message is actually sent.
 */
data class ChatInputState(
    val text: String = "",
    val manuallyEdited: Boolean = false,
) {
    /** User typing: always wins and marks the box as manually edited. */
    fun typed(newText: String): ChatInputState =
        copy(text = newText, manuallyEdited = true)

    /**
     * A speech partial may fill an empty box, but it never overwrites text the
     * user has typed.
     */
    fun partialReceived(partial: String, listening: Boolean): ChatInputState {
        if (!listening || partial.isBlank() || manuallyEdited || text.isNotBlank()) return this
        return copy(text = partial)
    }

    /**
     * Phase transitions never erase typed text. Returns the new state and the
     * new "was listening" flag.
     */
    fun phaseChanged(phase: Phase, wasListening: Boolean): Pair<ChatInputState, Boolean> {
        val nowListening = phase == Phase.LISTENING
        val listeningNow = wasListening || nowListening
        if (phase == Phase.IDLE && listeningNow && !manuallyEdited && text.isBlank()) {
            // Only clear a voice transcript that we put there ourselves.
            return copy(text = "") to false
        }
        if (phase == Phase.IDLE) return this to false
        return this to listeningNow
    }

    /** Text is cleared only after a message has actually been sent. */
    fun sent(): ChatInputState = copy(text = "", manuallyEdited = false)
}
package com.irfan.sokha.call

/** Pure helpers for the call helper. */
object CallPolicy {
    enum class State { IDLE, DIALING, IN_CALL, ENDED }

    fun nextState(current: State, event: String): State = when (current) {
        State.IDLE -> if (event == "dial") State.DIALING else current
        State.DIALING -> if (event == "connected") State.IN_CALL else if (event == "ended") State.ENDED else current
        State.IN_CALL -> if (event == "ended") State.ENDED else current
        State.ENDED -> if (event == "reset") State.IDLE else current
    }

    /** Whether a note can be taken during the call. */
    fun canTakeNote(state: State): Boolean = state == State.IN_CALL

    /** Build a call note memory line. */
    fun noteLine(contact: String, note: String): String =
        "কল নোট: $contact — $note"
}

package com.irfan.sokha.chat

import com.irfan.sokha.assistant.ChatMessage
import com.irfan.sokha.assistant.Role

/** Keeps the last [maxMessages] chat messages and trims long text. */
object ChatHistoryPolicy {
    const val DEFAULT_MAX = 100
    const val MAX_TEXT = 1200

    fun trim(messages: List<ChatMessage>, maxMessages: Int = DEFAULT_MAX): List<ChatMessage> =
        messages.takeLast(maxMessages.coerceAtLeast(1)).map { m ->
            if (m.text.length <= MAX_TEXT) m else m.copy(text = m.text.take(MAX_TEXT))
        }

    fun shouldPersist(role: Role): Boolean = role != Role.SYSTEM || true
}
package com.irfan.sokha

import com.irfan.sokha.assistant.ChatMessage
import com.irfan.sokha.assistant.Role
import com.irfan.sokha.chat.ChatHistoryPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatHistoryTrimTest {
    @Test
    fun trimsTo100() {
        val msgs = (1..120).map { ChatMessage(it.toLong(), Role.USER, "m$it") }
        val trimmed = ChatHistoryPolicy.trim(msgs, 100)
        assertEquals(100, trimmed.size)
        assertEquals("m21", trimmed.first().text)
    }
}
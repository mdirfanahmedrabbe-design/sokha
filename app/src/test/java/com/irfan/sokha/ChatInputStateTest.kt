package com.irfan.sokha

import com.irfan.sokha.assistant.Phase
import com.irfan.sokha.ui.ChatInputState
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatInputStateTest {
    @Test
    fun typedTextSurvivesPartialAndPhaseUpdates() {
        val typed = ChatInputState().typed("hello world")
        val afterPartial = typed.partialReceived("something else", true)
        assertEquals("hello world", afterPartial.text)
        val (afterPhase, _) = afterPartial.phaseChanged(Phase.IDLE, true)
        assertEquals("hello world", afterPhase.text)
    }

    @Test
    fun partialFillsEmptyBoxOnly() {
        val empty = ChatInputState().partialReceived("hi", true)
        assertEquals("hi", empty.text)
        val typed = ChatInputState().typed("mine").partialReceived("hi", true)
        assertEquals("mine", typed.text)
    }

    @Test
    fun textClearsOnlyOnSend() {
        val typed = ChatInputState().typed("to send")
        assertEquals("", typed.sent().text)
        assertEquals(false, typed.sent().manuallyEdited)
    }
}
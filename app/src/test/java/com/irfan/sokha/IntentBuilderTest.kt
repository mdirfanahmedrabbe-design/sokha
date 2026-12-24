package com.irfan.sokha

import com.irfan.sokha.assistant.IntentBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentBuilderTest {
    @Test
    fun buildsMailDraftIntent() {
        val spec = IntentBuilder.mailDraftSpec("a@b.com", "hi", "body")
        assertEquals(android.content.Intent.ACTION_SENDTO, spec.action)
        assertTrue(spec.data.startsWith("mailto:a@b.com"))
        assertEquals("hi", spec.extras[android.content.Intent.EXTRA_SUBJECT])
    }

    @Test
    fun buildsCalendarInsertIntent() {
        val spec = IntentBuilder.calendarInsertSpec("title", 1000L, 2000L, "note")
        assertEquals(android.content.Intent.ACTION_INSERT, spec.action)
        assertEquals("title", spec.extras[android.provider.CalendarContract.Events.TITLE])
    }
}
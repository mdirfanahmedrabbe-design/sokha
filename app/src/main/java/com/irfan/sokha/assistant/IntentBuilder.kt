package com.irfan.sokha.assistant

import android.content.Intent
import android.provider.CalendarContract

object IntentBuilder {
    data class MailDraft(val recipient: String, val subject: String, val body: String)
    data class CalendarEvent(val title: String, val beginTimeMs: Long, val endTimeMs: Long, val description: String, val location: String = "")

    data class IntentSpec(val action: String, val data: String, val extras: Map<String, Any?> = emptyMap())

    fun mailDraftSpec(recipient: String, subject: String, body: String): IntentSpec =
        IntentSpec(
            action = android.content.Intent.ACTION_SENDTO,
            data = if (recipient.isBlank()) "mailto:" else "mailto:$recipient",
            extras = mapOf(
                android.content.Intent.EXTRA_EMAIL to arrayOf(recipient),
                android.content.Intent.EXTRA_SUBJECT to subject,
                android.content.Intent.EXTRA_TEXT to body,
            ),
        )

    fun calendarInsertSpec(title: String, beginTimeMs: Long, endTimeMs: Long, description: String, location: String = ""): IntentSpec =
        IntentSpec(
            action = android.content.Intent.ACTION_INSERT,
            data = "content://com.android.calendar/events",
            extras = mapOf(
                android.provider.CalendarContract.Events.TITLE to title,
                android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME to beginTimeMs,
                android.provider.CalendarContract.EXTRA_EVENT_END_TIME to endTimeMs,
                android.provider.CalendarContract.Events.DESCRIPTION to description,
                android.provider.CalendarContract.Events.EVENT_LOCATION to location,
            ),
        )

    fun mailDraft(recipient: String, subject: String, body: String): IntentSpec = mailDraftSpec(recipient, subject, body)
    fun calendarInsert(title: String, beginTimeMs: Long, endTimeMs: Long, description: String, location: String = ""): IntentSpec =
        calendarInsertSpec(title, beginTimeMs, endTimeMs, description, location)

    fun mailDraftIntent(recipient: String, subject: String, body: String): Intent {
        val intent = Intent(Intent.ACTION_SENDTO)
        val uri = if (recipient.isBlank()) "mailto:" else "mailto:$recipient"
        intent.data = android.net.Uri.parse(uri)
        intent.putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
        intent.putExtra(Intent.EXTRA_SUBJECT, subject)
        intent.putExtra(Intent.EXTRA_TEXT, body)
        return intent
    }

    fun buildMailDraftIntent(recipient: String, subject: String, body: String): Intent =
        mailDraftIntent(recipient, subject, body)

    fun calendarInsertIntent(
        title: String,
        beginTimeMs: Long,
        endTimeMs: Long,
        description: String,
        location: String = "",
    ): Intent {
        val intent = Intent(Intent.ACTION_INSERT)
        intent.data = CalendarContract.Events.CONTENT_URI
        intent.putExtra(CalendarContract.Events.TITLE, title)
        intent.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginTimeMs)
        intent.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endTimeMs)
        intent.putExtra(CalendarContract.Events.DESCRIPTION, description)
        if (location.isNotBlank()) intent.putExtra(CalendarContract.Events.EVENT_LOCATION, location)
        return intent
    }

    fun buildCalendarInsertIntent(
        title: String,
        beginTimeMs: Long,
        endTimeMs: Long,
        description: String,
        location: String = "",
    ): Intent = calendarInsertIntent(title, beginTimeMs, endTimeMs, description, location)
}
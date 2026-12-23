package com.irfan.sokha.call

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.ContactsContract

class CallHelper(private val context: Context) {

    /** Look up a contact name and return a phone number (or null). */
    fun lookupContact(name: String): String? {
        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$name%"),
            null
        ) ?: return null
        return cursor.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }

    /** Dial a number or contact name. */
    fun dial(target: String): Intent? {
        val number = lookupContact(target) ?: target
        val uri = Uri.parse("tel:${Uri.encode(number)}")
        return Intent(Intent.ACTION_CALL, uri)
    }

    /** Toggle speaker during a call. */
    fun setSpeaker(on: Boolean) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.mode = AudioManager.MODE_IN_CALL
        am.isSpeakerphoneOn = on
    }

    /** Save a call note to memory (caller provides the memory store). */
    fun noteLine(contact: String, note: String): String = CallPolicy.noteLine(contact, note)
}

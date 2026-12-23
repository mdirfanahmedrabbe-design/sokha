package com.irfan.sokha.vault

import android.content.Context
import android.provider.Telephony

object OtpReader {
    fun readLatestCode(context: Context): String? {
        return try {
            val cursor = context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                arrayOf(Telephony.Sms.BODY, Telephony.Sms.DATE),
                null, null,
                "${Telephony.Sms.DATE} DESC",
            )
            cursor?.use {
                var count = 0
                while (it.moveToNext() && count < 5) {
                    count++
                    val body = it.getString(0) ?: continue
                    OtpExtractor.extractCode(body)?.let { code -> return code }
                }
            }
            null
        } catch (e: Exception) {
            null
        }
    }
}
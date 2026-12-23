package com.irfan.sokha

import com.irfan.sokha.vault.OtpExtractor
import org.junit.Assert.assertEquals
import org.junit.Test

class OtpExtractorTest {
    @Test
    fun extractsCode() {
        val sms = "Your verification code is 482910. Do not share."
        assertEquals("482910", OtpExtractor.extractCode(sms))
    }
}
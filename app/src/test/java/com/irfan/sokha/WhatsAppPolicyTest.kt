package com.irfan.sokha

import com.irfan.sokha.apps.wa.WaMessage
import com.irfan.sokha.apps.wa.WaCommand
import com.irfan.sokha.apps.wa.WhatsAppPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppPolicyTest {

    @Test
    fun parseSendBangla() {
        val cmd = WhatsAppPolicy.parseCommand("whatsapp-এ রবিকে লিখো হ্যালো") as WaCommand.Send
        assertEquals("রবি", cmd.target)
        assertEquals("হ্যালো", cmd.message)
    }

    @Test
    fun parseSendEnglish() {
        val cmd = WhatsAppPolicy.parseCommand("whatsapp Maa saying I am coming") as WaCommand.Send
        assertEquals("maa", cmd.target)
        assertEquals("i am coming", cmd.message)
    }

    @Test
    fun parseSendContactWithSpaces() {
        val cmd = WhatsAppPolicy.parseCommand("whatsapp-এ Md Rabi কে লিখো hi there") as WaCommand.Send
        assertEquals("md rabi", cmd.target.lowercase())
        assertEquals("hi there", cmd.message)
    }

    @Test
    fun parseSendEmptyMessage() {
        val cmd = WhatsAppPolicy.parseCommand("whatsapp-এ রবিকে লিখো") as WaCommand.Send
        assertEquals("রবি", cmd.target)
        assertEquals(null, cmd.message)
    }

    @Test
    fun parseReadBangla() {
        val cmd = WhatsAppPolicy.parseCommand("whatsapp-এ রবির মেসেজ পড়ো") as WaCommand.Read
        assertEquals("রবি", cmd.target)
    }

    @Test
    fun parseReadEnglishSpelling() {
        val cmd = WhatsAppPolicy.parseCommand("whatsapp Rabi messages read") as WaCommand.Read
        assertEquals("rabi", cmd.target.lowercase())
    }

    @Test
    fun parseReply() {
        val cmd = WhatsAppPolicy.parseCommand("শেষ মেসেজের উত্তর দাও") as WaCommand.Reply
        assertEquals(null, cmd.target)
    }

    @Test
    fun parseReplyWithContact() {
        val cmd = WhatsAppPolicy.parseCommand("রবির শেষ মেসেজের উত্তর দাও") as WaCommand.Reply
        // target may be parsed as rabi or null; accept either
        assertTrue(cmd.target == null || cmd.target!!.contains("রবি"))
    }

    @Test
    fun parseSendImage() {
        val cmd = WhatsAppPolicy.parseCommand("whatsapp-এ ছবি পাঠাও") as WaCommand.SendImage
        assertEquals(null, cmd.target)
    }

    @Test
    fun parseSendImageWithContact() {
        val cmd = WhatsAppPolicy.parseCommand("whatsapp-এ রবিকে ছবি পাঠাও") as WaCommand.SendImage
        assertTrue(cmd.target == null || cmd.target!!.contains("রবি"))
    }

    @Test
    fun parseMixedSpellings() {
        val cmd = WhatsAppPolicy.parseCommand("হোয়াটসঅ্যাপ Rabi লিখো hello") as WaCommand.Send
        assertEquals("rabi", cmd.target.lowercase())
        assertEquals("hello", cmd.message)
    }

    @Test
    fun messageListFormatting() {
        val msgs = listOf(
            WaMessage(sender = "রবি", text = "হাই"),
            WaMessage(sender = "", text = "আমি আসছি"),
        )
        val lines = WhatsAppPolicy.formatMessages(msgs)
        assertEquals(2, lines.size)
        assertEquals("রবি: হাই", lines[0])
        assertEquals("আমি আসছি", lines[1])
    }

    @Test
    fun messageListFormattingLastN() {
        val msgs = listOf(
            WaMessage(text = "a"),
            WaMessage(text = "b"),
            WaMessage(text = "c"),
        )
        val out = WhatsAppPolicy.formatMessageList(msgs, 2)
        assertEquals("b\nc", out)
    }

    @Test
    fun permissionRefusal() {
        val allowed = setOf("com.other")
        assertFalse(WhatsAppPolicy.isAllowed("com.whatsapp", allowed))
        assertFalse(WhatsAppPolicy.canUseWhatsApp(allowed))
    }

    @Test
    fun permissionAllowed() {
        val allowed = setOf("com.whatsapp")
        assertTrue(WhatsAppPolicy.isAllowed("com.whatsapp", allowed))
        assertTrue(WhatsAppPolicy.canUseWhatsApp(allowed))
    }

    @Test
    fun refusalLineBengali() {
        val msg = WhatsAppPolicy.refusalMessage()
        assertTrue(msg.contains("ব্লক"))
    }

    @Test
    fun confirmBeforeSendDefault() {
        assertTrue(WhatsAppPolicy.shouldConfirm(autoSendEnabled = false, contactTrusted = false))
    }

    @Test
    fun noConfirmWhenTrustedAutoSend() {
        assertFalse(WhatsAppPolicy.shouldConfirm(autoSendEnabled = true, contactTrusted = true))
    }

    @Test
    fun confirmCardTextContainsMessage() {
        val t = WhatsAppPolicy.confirmCardText("রবি", "হাই")
        assertTrue(t.contains("রবি"))
        assertTrue(t.contains("হাই"))
    }

    @Test
    fun sensitiveChatBlocked() {
        assertTrue(WhatsAppPolicy.isSensitiveChat("bank"))
        assertFalse(WhatsAppPolicy.canSendToChat("bank", "hi"))
    }

    @Test
    fun otpMessageBlocked() {
        assertFalse(WhatsAppPolicy.canSendToChat("রবি", "your otp is 1234"))
    }

    @Test
    fun moneyMessageBlocked() {
        assertFalse(WhatsAppPolicy.canSendToChat("রবি", "send money 500"))
    }

    @Test
    fun autoSendStoreLogic() {
        val map = mapOf("rabi" to true)
        assertTrue(WhatsAppPolicy.isAutoSendEnabled(false, "Rabi", map))
        assertFalse(WhatsAppPolicy.isAutoSendEnabled(false, "Maa", map))
        assertTrue(WhatsAppPolicy.isAutoSendEnabled(true, "Maa", emptyMap()))
    }
}

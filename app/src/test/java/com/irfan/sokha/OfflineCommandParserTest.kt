package com.irfan.sokha

import com.irfan.sokha.assistant.ConfirmParser
import com.irfan.sokha.assistant.OfflineCommand
import com.irfan.sokha.assistant.OfflineCommandParser
import com.irfan.sokha.assistant.SafetyPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineCommandParserTest {

    private fun parse(s: String): OfflineCommand = OfflineCommandParser.parse(s)

    @Test
    fun opensAppInBengaliAndEnglish() {
        val bn = parse("ইউটিউব খোলো") as OfflineCommand.OpenApp
        assertEquals("com.google.android.youtube", bn.packageName)

        val bn2 = parse("সেটিংস চালু করো") as OfflineCommand.OpenApp
        assertEquals("com.android.settings", bn2.packageName)

        val en = parse("Open YouTube") as OfflineCommand.OpenApp
        assertEquals("com.google.android.youtube", en.packageName)

        val unknown = parse("xyzq খোলো") as OfflineCommand.OpenApp
        assertEquals("xyzq", unknown.query)
        assertEquals(null, unknown.packageName)
    }

    @Test
    fun navigationCommands() {
        assertEquals(OfflineCommand.Back, parse("পিছনে যাও"))
        assertEquals(OfflineCommand.Back, parse("go back"))
        assertEquals(OfflineCommand.Home, parse("হোমে যাও"))
        assertEquals(OfflineCommand.Home, parse("go home"))
        assertEquals(OfflineCommand.Scroll("down"), parse("নিচে স্ক্রল করো"))
        assertEquals(OfflineCommand.Scroll("down"), parse("scroll down"))
        assertEquals(OfflineCommand.Scroll("up"), parse("উপরে স্ক্রল"))
        assertEquals(OfflineCommand.Scroll("up"), parse("scroll up"))
    }

    @Test
    fun stopCommands() {
        assertEquals(OfflineCommand.Stop, parse("থামো"))
        assertEquals(OfflineCommand.Stop, parse("stop"))
        assertEquals(OfflineCommand.Stop, parse("সেশন বন্ধ করো"))
    }

    @Test
    fun timeAndDate() {
        assertEquals(OfflineCommand.Time, parse("কয়টা বাজে"))
        assertEquals(OfflineCommand.Time, parse("what time is it"))
        assertEquals(OfflineCommand.Date, parse("আজকের তারিখ"))
        assertEquals(OfflineCommand.Date, parse("today's date"))
    }

    @Test
    fun flashlightAndVolume() {
        assertEquals(OfflineCommand.Flashlight(true), parse("টর্চ জ্বালাও"))
        assertEquals(OfflineCommand.Flashlight(false), parse("টর্চ নেভাও"))
        assertEquals(OfflineCommand.Flashlight(true), parse("turn on flashlight"))
        assertEquals(OfflineCommand.Volume("up"), parse("ভলিউম বাড়াও"))
        assertEquals(OfflineCommand.Volume("down"), parse("volume down"))
        assertEquals(OfflineCommand.Volume("mute"), parse("mute"))
    }

    @Test
    fun tapTextInBothLanguages() {
        val bn = parse("সেটিংস এ ক্লিক করো") as OfflineCommand.TapText
        assertEquals("সেটিংস", bn.text)
        val bn2 = parse("Save চাপো") as OfflineCommand.TapText
        assertEquals("save", bn2.text)
        val en = parse("tap Settings") as OfflineCommand.TapText
        assertEquals("settings", en.text)
        val en2 = parse("click on the Login button") as OfflineCommand.TapText
        assertEquals("login", en2.text)
    }

    @Test
    fun readScreenAndType() {
        assertEquals(OfflineCommand.ReadScreen, parse("স্ক্রিন পড়ো"))
        assertEquals(OfflineCommand.ReadScreen, parse("what's on screen"))
        val t = parse("লেখো আমি আসছি") as OfflineCommand.TypeText
        assertEquals("আমি আসছি", t.text)
        val e = parse("type hello world") as OfflineCommand.TypeText
        assertEquals("hello world", e.text)
    }

    @Test
    fun callCommands() {
        val bn = parse("মা কে কল করো") as OfflineCommand.Call
        assertEquals("মা", bn.target)
        val bn2 = parse("রাহিমকে ফোন করো") as OfflineCommand.Call
        assertEquals("রাহিম", bn2.target)
        val en = parse("call Maa") as OfflineCommand.Call
        assertEquals("maa", en.target)
        val digits = parse("call 01712345678") as OfflineCommand.Call
        assertEquals("01712345678", digits.target)
    }

    @Test
    fun whatsAppCommands() {
        val bn = parse("মাকে হোয়াটসঅ্যাপে মেসেজ লেখো আমি আসছি") as OfflineCommand.WhatsApp
        assertEquals("মা", bn.target)
        assertEquals("আমি আসছি", bn.message)
        val en = parse("whatsapp Maa saying I am coming") as OfflineCommand.WhatsApp
        assertEquals("maa", en.target)
        assertEquals("i am coming", en.message)
    }

    @Test
    fun alarmAndTimerWithBengaliDigits() {
        val a = parse("সকাল ৭টায় অ্যালার্ম দাও") as OfflineCommand.SetAlarm
        assertEquals(7, a.hour)
        assertEquals(0, a.minute)
        val b = parse("রাত ৯:৩০ এ অ্যালার্ম দাও") as OfflineCommand.SetAlarm
        assertEquals(21, b.hour)
        assertEquals(30, b.minute)
        val c = parse("set alarm 7:15 pm") as OfflineCommand.SetAlarm
        assertEquals(19, c.hour)
        assertEquals(15, c.minute)

        val t = parse("৫ মিনিটের টাইমার দাও") as OfflineCommand.SetTimer
        assertEquals(300, t.seconds)
        val t2 = parse("set a timer for 1 hour 30 minutes") as OfflineCommand.SetTimer
        assertEquals(5400, t2.seconds)
    }

    @Test
    fun unknownForGeneralQuestions() {
        assertEquals(OfflineCommand.Unknown, parse("বাংলাদেশের রাজধানী কোথায়"))
        assertEquals(OfflineCommand.Unknown, parse("who won the world cup"))
        assertEquals(OfflineCommand.Unknown, parse(""))
    }

    @Test
    fun confirmationParser() {
        assertTrue(ConfirmParser.isYes("হ্যাঁ"))
        assertTrue(ConfirmParser.isYes("হ্যাঁ পাঠাও"))
        assertTrue(ConfirmParser.isYes("yes"))
        assertTrue(ConfirmParser.isYes("ok do it"))
        assertFalse(ConfirmParser.isYes("না"))
        assertTrue(ConfirmParser.isNo("না"))
        assertTrue(ConfirmParser.isNo("cancel"))
        assertTrue(ConfirmParser.isNo("পাঠিও না"))
        assertFalse(ConfirmParser.isNo("হ্যাঁ"))
    }

    @Test
    fun safetyPolicyFlagsSensitiveButtons() {
        assertTrue(SafetyPolicy.isSensitive("Send"))
        assertTrue(SafetyPolicy.isSensitive("Place order"))
        assertTrue(SafetyPolicy.isSensitive("Pay now"))
        assertTrue(SafetyPolicy.isSensitive("পাঠাও"))
        assertTrue(SafetyPolicy.isSensitive("বিকাশ"))
        assertFalse(SafetyPolicy.isSensitive("Settings"))
        assertFalse(SafetyPolicy.isSensitive("Cancelled"))
    }
}

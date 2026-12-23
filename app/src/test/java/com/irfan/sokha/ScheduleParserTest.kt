package com.irfan.sokha

import com.irfan.sokha.schedule.ScheduleParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ScheduleParserTest {

    /** Fixed "now": 15 June 2026, 10:00:00 local time. */
    private fun fixedNow(): Long = Calendar.getInstance().apply {
        set(2026, Calendar.JUNE, 15, 10, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun expected(hour: Int, minute: Int, dayOffset: Int = 0): Long = Calendar.getInstance().apply {
        timeInMillis = fixedNow()
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, dayOffset)
    }.timeInMillis

    @Test
    fun parseClockBengaliWords() {
        val morning = ScheduleParser.parseClock("সকাল ৮টা")
        assertNotNull(morning)
        assertEquals(8, morning!!.hour)
        assertEquals(0, morning.minute)

        val afternoon = ScheduleParser.parseClock("৩টায়")
        assertNotNull(afternoon)
        assertEquals(15, afternoon!!.hour)
        assertEquals(0, afternoon.minute)

        val evening = ScheduleParser.parseClock("সন্ধ্যা ৭টা ৩০ মিনিটে")
        assertNotNull(evening)
        assertEquals(19, evening!!.hour)
        assertEquals(30, evening.minute)

        val midnight = ScheduleParser.parseClock("রাত ১২টা")
        assertNotNull(midnight)
        assertEquals(0, midnight!!.hour)

        val colon = ScheduleParser.parseClock("৮:৩০")
        assertNotNull(colon)
        assertEquals(8, colon!!.hour)
        assertEquals(30, colon.minute)
    }

    @Test
    fun dailyMorningNewsCommand() {
        val p = ScheduleParser.parse("প্রতিদিন সকাল ৮টায় খবর পড়ো", fixedNow())
        assertNotNull(p)
        assertEquals("খবর পড়ো", p!!.command)
        assertTrue(p.repeatDaily)
        assertEquals(8, p.hour)
        assertEquals(0, p.minute)
        assertFalse(p.reminder)
        // 8 AM already passed at 10:00, so the next run is tomorrow 8 AM.
        assertEquals(expected(8, 0, dayOffset = 1), p.triggerAtMs)
        assertTrue(p.labelBn.startsWith("প্রতিদিন"))
    }

    @Test
    fun callAtThreeToday() {
        val p = ScheduleParser.parse("৩টায় মাকে ফোন করো", fixedNow())
        assertNotNull(p)
        assertEquals("মাকে ফোন করো", p!!.command)
        assertFalse(p.repeatDaily)
        assertEquals(15, p.hour)
        assertEquals(0, p.minute)
        assertEquals(expected(15, 0), p.triggerAtMs)
    }

    @Test
    fun reminderInTenMinutes() {
        val now = fixedNow()
        val p = ScheduleParser.parse("১০ মিনিট পরে আমাকে মনে করাও", now)
        assertNotNull(p)
        assertEquals("আমাকে মনে করাও", p!!.command)
        assertEquals(now + 10 * 60 * 1000L, p.triggerAtMs)
        assertFalse(p.repeatDaily)
        assertTrue(p.reminder)
        assertTrue(p.labelBn.contains("মিনিট"))
        assertFalse(ScheduleParser.parse("প্রতিদিন সকাল ৮টায় খবর পড়ো", now)!!.reminder)
    }

    @Test
    fun eveningCommandParses() {
        val p = ScheduleParser.parse("সন্ধ্যা ৭টায় খবর দেখো", fixedNow())
        assertNotNull(p)
        assertEquals("খবর দেখো", p!!.command)
        assertEquals(19, p.hour)
        assertEquals(0, p.minute)
        assertFalse(p.repeatDaily)
        assertEquals(expected(19, 0), p.triggerAtMs)
    }

    @Test
    fun relativeEnglishCommand() {
        val now = fixedNow()
        val p = ScheduleParser.parse("in 10 minutes remind me", now)
        assertNotNull(p)
        assertEquals(now + 10 * 60 * 1000L, p!!.triggerAtMs)
        assertEquals("remind me", p.command)
        assertTrue(p.reminder)
    }

    @Test
    fun plainCommandsAreNotSchedules() {
        assertNull(ScheduleParser.parse("আজ কী তারিখ", fixedNow()))
        assertNull(ScheduleParser.parse("৩ বার স্ক্রল করো", fixedNow()))
        assertNull(ScheduleParser.parse("খবর পড়ো", fixedNow()))
        assertNull(ScheduleParser.parse("প্রতিদিন খবর পড়ো", fixedNow()))
        assertNull(ScheduleParser.parse("", fixedNow()))
    }

    @Test
    fun reminderCommandDetection() {
        assertTrue(ScheduleParser.isReminderCommand("আমাকে মনে করাও"))
        assertTrue(ScheduleParser.isReminderCommand("remind me"))
        assertFalse(ScheduleParser.isReminderCommand("মাকে ফোন করো"))
        assertFalse(ScheduleParser.isReminderCommand("খবর পড়ো"))
    }

    @Test
    fun nextDailyAdvancesToTomorrowWhenTimePassed() {
        val now = fixedNow() // 10:00
        val nextMorning = ScheduleParser.nextDailyMs(8, 0, now)
        assertEquals(expected(8, 0, dayOffset = 1), nextMorning)
        val nextEvening = ScheduleParser.nextDailyMs(19, 30, now)
        assertEquals(expected(19, 30), nextEvening)
        assertTrue(nextMorning > now)
    }
}

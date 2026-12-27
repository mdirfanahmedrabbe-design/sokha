package com.irfan.sokha

import com.irfan.sokha.schedule.ScheduleParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleParsingExtraTest {
    private fun now() = 1700000000000L // arbitrary fixed-ish

    @Test
    fun parsesDailyAtTime() {
        val p = ScheduleParser.parse("প্রতিদিন সকাল ৯টায় খবর পড়ো", now())
        assertNotNull(p)
        assertTrue(p!!.repeatDaily)
        assertEquals(9, p.hour)
    }

    @Test
    fun parsesMinutesLater() {
        val p = ScheduleParser.parse("১০ মিনিট পর আমাকে মনে করাও", now())
        assertNotNull(p)
        assertEquals(false, p!!.repeatDaily)
        assertTrue(p.triggerAtMs > now())
    }

    @Test
    fun parsesTomorrowAtTime() {
        val p = ScheduleParser.parse("আগামীকাল সকাল ৯টায় মাকে ফোন করো", now())
        assertNotNull(p)
        assertEquals(9, p!!.hour)
    }
}
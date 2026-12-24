package com.irfan.sokha

import com.irfan.sokha.battery.BatteryCarePolicy
import com.irfan.sokha.briefing.BriefingPolicy
import com.irfan.sokha.expense.Expense
import com.irfan.sokha.expense.ExpensePolicy
import com.irfan.sokha.notes.Note
import com.irfan.sokha.notes.NotesPolicy
import com.irfan.sokha.storage.StorageCleanerPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage15PolicyTest {
    @Test
    fun expenseTotalsAndCategories() {
        val now = 1_700_000_000_000L
        val list = listOf(
            Expense("1", 100, "খাবার", "", now),
            Expense("2", 50, "যাতায়াত", "", now),
            Expense("3", 200, "খাবার", "", now - 10L * 86400000),
        )
        assertEquals(150, ExpensePolicy.todayTotal(list, now))
        assertEquals(150, ExpensePolicy.weekTotal(list, now))
        val cats = ExpensePolicy.categoryTotals(list, null)
        assertEquals(300, cats["খাবার"])
        assertEquals(50, cats["যাতায়াত"])
    }

    @Test
    fun noteSearch() {
        val notes = listOf(Note("1", "milk buy"), Note("2", "study plan"))
        assertEquals(1, NotesPolicy.search(notes, "milk").size)
    }

    @Test
    fun cleanerPolicy() {
        val cache = "/data/cache"
        val dl = "/sdcard/Download/Sokha"
        assertTrue(StorageCleanerPolicy.isAllowedToDelete("$cache/x", cache, dl))
        assertTrue(!StorageCleanerPolicy.isAllowedToDelete("/sdcard/DCIM/photo.jpg", cache, dl))
    }

    @Test
    fun batteryPause() {
        assertTrue(BatteryCarePolicy.shouldPauseHeavyWork(15, false))
        assertTrue(!BatteryCarePolicy.shouldPauseHeavyWork(50, false))
    }

    @Test
    fun briefingText() {
        val text = BriefingPolicy.buildBriefing(listOf("r1"), listOf("t1"), 100, "bat", "store")
        assertTrue(text.contains("রিমাইন্ডার"))
        assertTrue(text.contains("100"))
    }

    @Test
    fun backupVersion() {
        assertEquals(2, com.irfan.sokha.backup.BackupPolicy.FORMAT_VERSION)
    }
}

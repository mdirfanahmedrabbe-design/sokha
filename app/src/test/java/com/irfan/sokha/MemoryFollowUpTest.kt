package com.irfan.sokha

import com.irfan.sokha.memory.MemoryPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryFollowUpTest {
    @Test
    fun parsesCorrectFollowUp() {
        val f = MemoryPolicy.parseMemoryFollowUp("সংশোধন m1 নতুন লেখা")
        assertTrue(f is MemoryPolicy.MemoryFollowUp.Correct)
        assertEquals("m1", (f as MemoryPolicy.MemoryFollowUp.Correct).id)
        assertEquals("নতুন লেখা", f.text)
    }

    @Test
    fun parsesForgetArchiveRestoreDedupeBackup() {
        assertTrue(MemoryPolicy.parseMemoryFollowUp("ভুলে যাও m2") is MemoryPolicy.MemoryFollowUp.Forget)
        assertTrue(MemoryPolicy.parseMemoryFollowUp("আর্কাইভ m3") is MemoryPolicy.MemoryFollowUp.Archive)
        assertTrue(MemoryPolicy.parseMemoryFollowUp("রিস্টোর m4") is MemoryPolicy.MemoryFollowUp.Restore)
        assertTrue(MemoryPolicy.parseMemoryFollowUp("ডুপ্লিকেট") is MemoryPolicy.MemoryFollowUp.Dedupe)
        assertTrue(MemoryPolicy.parseMemoryFollowUp("ব্যাকআপ") is MemoryPolicy.MemoryFollowUp.Backup)
    }

    @Test
    fun parsesRestoreBackupJson() {
        val f = MemoryPolicy.parseMemoryFollowUp("{\"memories\":[]}")
        assertTrue(f is MemoryPolicy.MemoryFollowUp.RestoreBackup)
    }
}
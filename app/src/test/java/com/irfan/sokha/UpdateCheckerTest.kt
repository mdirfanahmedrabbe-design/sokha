package com.irfan.sokha

import com.irfan.sokha.task.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun parseVersionCode_found() {
        val body = "Some text\nversionCode=42\nmore"
        assertEquals(42, UpdateChecker.parseVersionCode(body))
    }

    @Test
    fun parseVersionCode_missing() {
        assertEquals(null, UpdateChecker.parseVersionCode("no version here"))
        assertEquals(null, UpdateChecker.parseVersionCode(null))
        assertEquals(null, UpdateChecker.parseVersionCode(""))
    }

    @Test
    fun isNewer_newer() {
        assertTrue(UpdateChecker.isNewer(5, 3))
    }

    @Test
    fun isNewer_equal() {
        assertFalse(UpdateChecker.isNewer(5, 5))
    }

    @Test
    fun isNewer_older() {
        assertFalse(UpdateChecker.isNewer(3, 5))
    }

    @Test
    fun isNewer_nullRemote() {
        assertFalse(UpdateChecker.isNewer(null, 5))
    }
}

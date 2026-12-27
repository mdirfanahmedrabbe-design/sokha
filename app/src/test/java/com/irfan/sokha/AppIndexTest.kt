package com.irfan.sokha

import com.irfan.sokha.apps.AppIndex
import com.irfan.sokha.apps.AppResolution
import com.irfan.sokha.apps.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIndexTest {
    private val apps = listOf(
        InstalledApp("com.whatsapp", "WhatsApp"),
        InstalledApp("com.facebook.katana", "Facebook"),
        InstalledApp("com.android.camera2", "Camera"),
    )

    @Test
    fun matchesBengaliAlias() {
        val r = AppIndex.resolve("হোয়াটসঅ্যাপ", apps)
        assertTrue(r is AppResolution.Found)
        assertEquals("com.whatsapp", (r as AppResolution.Found).app.packageName)
    }

    @Test
    fun matchesEnglishAlias() {
        val r = AppIndex.resolve("whatsapp", apps)
        assertTrue(r is AppResolution.Found)
        assertEquals("com.whatsapp", (r as AppResolution.Found).app.packageName)
    }

    @Test
    fun unsurePathAsks() {
        val dup = listOf(
            InstalledApp("com.a", "Chat", aliases = listOf("chat")),
            InstalledApp("com.b", "Chats", aliases = listOf("chat")),
        )
        val r = AppIndex.resolve("chat", dup)
        assertTrue(r is AppResolution.Unsure)
        assertTrue(AppIndex.shouldAsk(r))
    }
}
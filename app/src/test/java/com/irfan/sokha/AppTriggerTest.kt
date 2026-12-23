package com.irfan.sokha

import com.irfan.sokha.apps.AppTriggerPolicy
import com.irfan.sokha.apps.CustomApp
import com.irfan.sokha.apps.PlannedStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppTriggerTest {

    private val apps = listOf(
        CustomApp("a1", "স্টুডিও", "com.toonova.app", "Toonova", steps = listOf("wait:1500")),
        CustomApp("a2", "ফেসবুক", "com.facebook.katana", "Facebook"),
        CustomApp("a3", "বুক", "com.example.book", "Book"),
    )

    @Test
    fun matchesBengaliOpenCommand() {
        val m = AppTriggerPolicy.matchOpen("স্টুডিও খোলো", apps)
        assertNotNull(m)
        assertEquals("com.toonova.app", m!!.packageName)
    }

    @Test
    fun matchesBareTriggerAndEnglishOpen() {
        assertEquals("com.toonova.app", AppTriggerPolicy.matchOpen("স্টুডিও", apps)?.packageName)
        assertEquals("com.toonova.app", AppTriggerPolicy.matchOpen("open স্টুডিও", apps)?.packageName)
        assertEquals("com.toonova.app", AppTriggerPolicy.matchOpen("স্টুডিও চালাও", apps)?.packageName)
    }

    @Test
    fun matchesLongestTriggerFirst() {
        val m = AppTriggerPolicy.matchOpen("ফেসবুক খোলো", apps)
        assertEquals("com.facebook.katana", m?.packageName)
    }

    @Test
    fun ignoresUnrelatedCommands() {
        assertNull(AppTriggerPolicy.matchOpen("আজ আবহাওয়া কেমন", apps))
        assertNull(AppTriggerPolicy.matchOpen("নিচে স্ক্রল করো", apps))
        assertNull(AppTriggerPolicy.matchOpen("স্টুডিও খোলো", emptyList()))
    }

    @Test
    fun parsesStepLines() {
        assertEquals(PlannedStep.Tap("Search"), AppTriggerPolicy.parseStep("tap:Search"))
        assertEquals(PlannedStep.Type("গান"), AppTriggerPolicy.parseStep("type:গান"))
        assertEquals(PlannedStep.Wait(1500), AppTriggerPolicy.parseStep("wait:1500"))
        assertEquals(PlannedStep.Wait(800), AppTriggerPolicy.parseStep("wait"))
        assertEquals(PlannedStep.Scroll("down"), AppTriggerPolicy.parseStep("scroll:down"))
        assertEquals(PlannedStep.Scroll("up"), AppTriggerPolicy.parseStep("scroll:up"))
        assertEquals(PlannedStep.Back, AppTriggerPolicy.parseStep("back"))
        assertEquals(PlannedStep.Home, AppTriggerPolicy.parseStep("home"))
        assertEquals(PlannedStep.Tap("Settings"), AppTriggerPolicy.parseStep("Settings"))
        assertNull(AppTriggerPolicy.parseStep("   "))
    }

    @Test
    fun templatesCoverSocialApps() {
        val packages = AppTriggerPolicy.TEMPLATES.map { it.packageName }.toSet()
        assertTrue(packages.contains("com.facebook.katana"))
        assertTrue(packages.contains("com.facebook.orca"))
        assertTrue(packages.contains("com.whatsapp"))
        assertTrue(packages.contains("com.instagram.android"))
        assertTrue(packages.contains("com.google.android.youtube"))
        assertTrue(packages.contains("com.zhiliaoapp.musically"))
        assertTrue(packages.contains("org.telegram.messenger"))
        assertTrue(packages.contains("com.twitter.android"))
    }

    @Test
    fun trimCapsCountAndReplacesSameTrigger() {
        val list = (1..70).map { CustomApp("id$it", "ট্রিগার $it", "com.example.app$it", "App $it", createdAtMs = it.toLong()) }
        val trimmed = AppTriggerPolicy.trim(list)
        assertEquals(AppTriggerPolicy.MAX_APPS, trimmed.size)

        val dup = listOf(
            CustomApp("old", "স্টুডিও", "com.old", "Old", createdAtMs = 1),
            CustomApp("new", "স্টুডিও", "com.new", "New", createdAtMs = 2),
        )
        val deduped = AppTriggerPolicy.trim(dup)
        assertEquals(1, deduped.size)
        assertEquals("com.new", deduped.first().packageName)
    }

    @Test
    fun jsonRoundTrip() {
        val back = AppTriggerPolicy.fromJson(AppTriggerPolicy.toJson(apps))
        assertEquals(apps, back)
        assertTrue(AppTriggerPolicy.fromJson("bad").isEmpty())
    }
}

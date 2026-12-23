package com.irfan.sokha

import com.irfan.sokha.perf.LightModePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LightModePolicyTest {
    private val gb = 1024L * 1024L * 1024L

    @Test
    fun lowRamDeviceAlwaysGetsLightMode() {
        assertTrue(LightModePolicy.shouldEnableByDefault(totalMemBytes = 8 * gb, isLowRamDevice = true))
        assertTrue(LightModePolicy.shouldEnableByDefault(totalMemBytes = 2 * gb, isLowRamDevice = true))
    }

    @Test
    fun phonesUnderThreeGbGetLightModeByDefault() {
        assertTrue(LightModePolicy.shouldEnableByDefault(2 * gb, false))
        assertTrue(LightModePolicy.shouldEnableByDefault(2_999_000_000L, false))
        assertTrue(LightModePolicy.shouldEnableByDefault(3 * gb - 1, false))
    }

    @Test
    fun phonesWithThreeGbOrMoreKeepNormalMode() {
        assertFalse(LightModePolicy.shouldEnableByDefault(3 * gb, false))
        assertFalse(LightModePolicy.shouldEnableByDefault(4 * gb, false))
        assertFalse(LightModePolicy.shouldEnableByDefault(8 * gb, false))
    }

    @Test
    fun lightModeCapsScreenshotSize() {
        val light = LightModePolicy.visionSpec(true)
        assertEquals(720, light.maxWidth)
        assertEquals(60, light.jpegQuality)
        assertEquals(3, light.maxBitmaps)

        val normal = LightModePolicy.visionSpec(false)
        assertTrue(normal.maxWidth > light.maxWidth)
        assertEquals(3, normal.maxBitmaps)
        assertTrue(light.maxBitmaps <= LightModePolicy.MAX_RETAINED_BITMAPS)
    }

    @Test
    fun visionIsSkippedWhenFreeMemoryIsLow() {
        val mb = 1024L * 1024L
        assertFalse(LightModePolicy.canUseVision(availMemBytes = 30 * mb, lightMode = true))
        assertFalse(LightModePolicy.canUseVision(availMemBytes = 95 * mb, lightMode = true))
        assertTrue(LightModePolicy.canUseVision(availMemBytes = 96 * mb, lightMode = true))
        assertTrue(LightModePolicy.canUseVision(availMemBytes = 400 * mb, lightMode = true))
        // Normal mode needs less headroom than light mode.
        assertTrue(LightModePolicy.canUseVision(availMemBytes = 60 * mb, lightMode = false))
        assertFalse(LightModePolicy.canUseVision(availMemBytes = 10 * mb, lightMode = false))
    }

    @Test
    fun lightModeSendsScreenshotOnlyWhenTheTreeHasNoText() {
        // Light mode: empty screen only
        assertTrue(LightModePolicy.shouldSendScreenshot(true, lightMode = true, screenTextLength = 0, canUseVision = true))
        assertFalse(LightModePolicy.shouldSendScreenshot(true, lightMode = true, screenTextLength = 5, canUseVision = true))
        assertFalse(LightModePolicy.shouldSendScreenshot(true, lightMode = true, screenTextLength = 300, canUseVision = true))
        // Normal mode: nearly empty screens too
        assertTrue(LightModePolicy.shouldSendScreenshot(true, lightMode = false, screenTextLength = 10, canUseVision = true))
        assertFalse(LightModePolicy.shouldSendScreenshot(true, lightMode = false, screenTextLength = 300, canUseVision = true))
        // Never when disabled or memory is low
        assertFalse(LightModePolicy.shouldSendScreenshot(false, lightMode = true, screenTextLength = 0, canUseVision = true))
        assertFalse(LightModePolicy.shouldSendScreenshot(true, lightMode = true, screenTextLength = 0, canUseVision = false))
    }
}

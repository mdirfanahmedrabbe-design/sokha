package com.irfan.sokha.perf

/** Size limits for an optional screenshot sent to Gemini. */
data class VisionSpec(val maxWidth: Int, val jpegQuality: Int, val maxBitmaps: Int)

/**
 * Pure decisions for "হালকা মোড" (light mode) on 2 GB RAM phones.
 * No Android imports, so everything here is unit tested.
 */
object LightModePolicy {
    /** Phones with less than 3 GB total RAM default to light mode. */
    const val LOW_RAM_TOTAL_BYTES = 3L * 1024L * 1024L * 1024L

    /** Never ask for a screenshot when free memory is below this. */
    const val MIN_FREE_MEMORY_FOR_VISION_BYTES = 96L * 1024L * 1024L

    /** At most this many captured bitmaps are tracked; older ones are recycled. */
    const val MAX_RETAINED_BITMAPS = 3

    const val MAX_SCREEN_TEXT_CHARS = 4000
    const val MAX_HISTORY_TURNS = 6

    /** ON by default on Android Go / low RAM devices or when total memory is under 3 GB. */
    fun shouldEnableByDefault(totalMemBytes: Long, isLowRamDevice: Boolean): Boolean =
        isLowRamDevice || totalMemBytes < LOW_RAM_TOTAL_BYTES

    fun visionSpec(lightMode: Boolean): VisionSpec =
        if (lightMode) VisionSpec(maxWidth = 720, jpegQuality = 60, maxBitmaps = MAX_RETAINED_BITMAPS)
        else VisionSpec(maxWidth = 1080, jpegQuality = 70, maxBitmaps = MAX_RETAINED_BITMAPS)

    /** Vision needs free memory. Light mode keeps a higher safety margin. */
    fun canUseVision(availMemBytes: Long, lightMode: Boolean): Boolean {
        val need = if (lightMode) MIN_FREE_MEMORY_FOR_VISION_BYTES else MIN_FREE_MEMORY_FOR_VISION_BYTES / 2
        return availMemBytes >= need
    }

    /**
     * Light mode sends a screenshot only when the accessibility tree gave no usable text.
     * Normal mode sends one for nearly empty screens too.
     */
    fun shouldSendScreenshot(
        screenshotEnabled: Boolean,
        lightMode: Boolean,
        screenTextLength: Int,
        canUseVision: Boolean,
    ): Boolean {
        if (!screenshotEnabled || !canUseVision) return false
        return if (lightMode) screenTextLength == 0 else screenTextLength < 40
    }
}

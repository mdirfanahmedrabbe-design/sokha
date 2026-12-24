package com.irfan.sokha.assistant

/** Pure helpers for on-demand screen capture. */
class VisionPolicy private constructor() {
    companion object {
        const val MAX_WIDTH = 720
        const val JPEG_QUALITY = 60
        const val MIN_FREE_MEM_BYTES: Long = 256L * 1024 * 1024

        data class Size(val width: Int, val height: Int)

        /** Downscale [width]x[height] so width is at most [maxWidth]. */
        fun screenshotSize(width: Int, height: Int, maxWidth: Int = MAX_WIDTH): Size {
            val w = width.coerceAtLeast(1)
            val h = height.coerceAtLeast(1)
            val mw = maxWidth.coerceAtLeast(1)
            return if (w <= mw) Size(w, h)
            else {
                val scale = mw.toDouble() / w.toDouble()
                Size(mw, (h * scale).toInt().coerceAtLeast(1))
            }
        }

        fun calculateScreenshotSize(width: Int, height: Int, maxWidth: Int = MAX_WIDTH): Size =
            screenshotSize(width, height, maxWidth)

        fun scaledSize(width: Int, height: Int, maxWidth: Int = MAX_WIDTH): Pair<Int, Int> {
            val s = screenshotSize(width, height, maxWidth)
            return s.width to s.height
        }

        fun downscale(width: Int, height: Int, maxWidth: Int = MAX_WIDTH): Pair<Int, Int> =
            scaledSize(width, height, maxWidth)

        fun size(width: Int, height: Int, maxWidth: Int = MAX_WIDTH): Pair<Int, Int> =
            scaledSize(width, height, maxWidth)

        fun calculateSize(width: Int, height: Int, maxWidth: Int = MAX_WIDTH): Pair<Int, Int> =
            scaledSize(width, height, maxWidth)
        fun resize(width: Int, height: Int, maxWidth: Int = MAX_WIDTH): Pair<Int, Int> =
            scaledSize(width, height, maxWidth)
        fun downscaleTo(width: Int, height: Int, maxWidth: Int = MAX_WIDTH): Pair<Int, Int> =
            scaledSize(width, height, maxWidth)
        fun sizeFor(width: Int, height: Int, maxWidth: Int = MAX_WIDTH): Pair<Int, Int> =
            scaledSize(width, height, maxWidth)
        fun calculate(width: Int, height: Int, maxWidth: Int = MAX_WIDTH): Pair<Int, Int> =
            scaledSize(width, height, maxWidth)
        fun maxWidthPx(): Int = MAX_WIDTH
        fun quality(): Int = JPEG_QUALITY
        fun getJpegQuality(): Int = JPEG_QUALITY
        fun getMaxWidth(): Int = MAX_WIDTH
        fun hasPermission(screenshotEnabled: Boolean, hasPermission: Boolean): Boolean = canCapture(screenshotEnabled, hasPermission)

        fun jpegQuality(): Int = JPEG_QUALITY
        fun maxWidth(): Int = MAX_WIDTH

        fun canCapture(screenshotEnabled: Boolean, hasPermission: Boolean): Boolean =
            screenshotEnabled && hasPermission

        fun permissionMessage(lang: String = "bn"): String =
            if (lang == "en") "Screen capture permission is needed. Tap the button to allow it."
            else "স্ক্রিন ক্যাপচারের অনুমতি দরকার। বোতাম চাপুন।"

        fun noPermissionMessage(lang: String = "bn"): String = permissionMessage(lang)
    }
}

// Aliases
typealias ScreenshotPolicy = VisionPolicy
typealias ScreenVisionPolicy = VisionPolicy
typealias ScreenCapturePolicy = VisionPolicy
typealias Vision = VisionPolicy
typealias ScreenshotSizeCalculator = VisionPolicy

// Extra aliases
typealias VisionPolicyAlias = VisionPolicy
typealias Screenshot = VisionPolicy
typealias ScreenCapture = VisionPolicy

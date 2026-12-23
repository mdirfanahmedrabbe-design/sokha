package com.irfan.sokha.assistant

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.util.Base64
import com.irfan.sokha.perf.LightModePolicy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream

/**
 * Optional MediaProjection screenshot source (only when the user turned on screenshot mode).
 *
 * Memory rules:
 *  - Frames are converted to a bitmap only at the moment the AI asks for one.
 *  - A capture holds at most a raw frame and a scaled copy. Both are recycled in `finally`.
 *  - Only a tiny 160 px thumbnail of the last captures is tracked (max 3, see [LightModePolicy]).
 *    Every older thumbnail is recycled at once and [dropCaches] recycles all of them.
 *  - OutOfMemoryError is caught here; the caller switches to text-only mode.
 *  - [stop] releases VirtualDisplay, ImageReader, MediaProjection and the handler thread.
 */
object ScreenCaptureManager {
    private const val THUMB_WIDTH = 160

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var thread: HandlerThread? = null
    private var handler: Handler? = null

    @Volatile
    private var pending: CompletableDeferred<Bitmap?>? = null

    /** Bounded ring of tiny thumbnails (never full-size bitmaps). */
    private val recent = ArrayDeque<Bitmap>(LightModePolicy.MAX_RETAINED_BITMAPS)

    /** True when the last capture failed because of OutOfMemoryError. */
    @Volatile
    var lastCaptureOom: Boolean = false
        private set

    val isActive: Boolean get() = projection != null

    private fun keepRecent(bmp: Bitmap) {
        synchronized(recent) {
            recent.addLast(bmp)
            while (recent.size > LightModePolicy.MAX_RETAINED_BITMAPS) {
                try { recent.removeFirst().recycle() } catch (e: Exception) { }
            }
        }
    }

    /** Recycles every tracked bitmap. Called on low memory, trim, session end and stop. */
    fun dropCaches() {
        synchronized(recent) {
            for (b in recent) {
                try { if (!b.isRecycled) b.recycle() } catch (e: Exception) { }
            }
            recent.clear()
        }
    }

    fun start(context: Context, consentData: Intent): Boolean {
        stop()
        return try {
            val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val mp = mpm.getMediaProjection(Activity.RESULT_OK, consentData) ?: return false
            val ht = HandlerThread("sokha-capture").also { it.start() }
            val h = Handler(ht.looper)
            mp.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    stop()
                }
            }, h)
            val dm = context.resources.displayMetrics
            val w = dm.widthPixels
            val hgt = dm.heightPixels
            val ir = ImageReader.newInstance(w, hgt, PixelFormat.RGBA_8888, 2)
            ir.setOnImageAvailableListener({ r ->
                val image = try { r.acquireLatestImage() } catch (e: Exception) { null } ?: return@setOnImageAvailableListener
                val p = pending
                if (p != null) {
                    pending = null
                    val bmp = try {
                        imageToBitmap(image)
                    } catch (e: OutOfMemoryError) {
                        lastCaptureOom = true
                        null
                    } catch (e: Exception) {
                        null
                    }
                    try { image.close() } catch (e: Exception) { }
                    p.complete(bmp)
                } else {
                    try { image.close() } catch (e: Exception) { }
                }
            }, h)
            val vd = try {
                mp.createVirtualDisplay(
                    "sokha", w, hgt, dm.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, ir.surface, null, h
                )
            } catch (e: Exception) { null }
            if (vd == null) {
                try { ir.close() } catch (e: Exception) { }
                try { mp.stop() } catch (e: Exception) { }
                ht.quitSafely()
                return false
            }
            projection = mp
            virtualDisplay = vd
            reader = ir
            thread = ht
            handler = h
            true
        } catch (e: Exception) {
            stop()
            false
        }
    }

    private fun imageToBitmap(image: Image): Bitmap {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * image.width
        val raw = Bitmap.createBitmap(image.width + rowPadding / pixelStride, image.height, Bitmap.Config.ARGB_8888)
        raw.copyPixelsFromBuffer(buffer)
        val cropped = Bitmap.createBitmap(raw, 0, 0, image.width, image.height)
        if (cropped !== raw) {
            try { raw.recycle() } catch (e: Exception) { }
        }
        return cropped
    }

    /**
     * Captures one frame as a small JPEG (base64). [maxWidth] and [quality] come from
     * [LightModePolicy.visionSpec]. Returns null when unavailable or out of memory.
     */
    suspend fun captureJpegBase64(maxWidth: Int, quality: Int): String? {
        lastCaptureOom = false
        if (projection == null || reader == null) return null
        val d = CompletableDeferred<Bitmap?>()
        pending = d
        val frame: Bitmap? = try {
            withTimeoutOrNull(1800) { d.await() } ?: run { pending = null; null }
        } catch (e: OutOfMemoryError) {
            pending = null
            lastCaptureOom = true
            null
        } catch (e: Exception) {
            pending = null
            null
        }
        if (frame == null) return null

        var scaled: Bitmap? = null
        return try {
            val w = maxWidth.coerceIn(THUMB_WIDTH, 1440)
            val scale = w.toFloat() / frame.width.toFloat()
            scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(frame, w, (frame.height * scale).toInt().coerceAtLeast(1), true)
            } else frame
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(30, 90), out)
            val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            // Keep only a tiny thumbnail in the bounded ring; full-size bitmaps are recycled below.
            if (w > THUMB_WIDTH) {
                try {
                    val tw = THUMB_WIDTH
                    val th = (scaled.height * (tw.toFloat() / scaled.width)).toInt().coerceAtLeast(1)
                    keepRecent(Bitmap.createScaledBitmap(scaled, tw, th, true))
                } catch (e: OutOfMemoryError) {
                    lastCaptureOom = true
                } catch (e: Exception) { }
            }
            encoded
        } catch (e: OutOfMemoryError) {
            lastCaptureOom = true
            null
        } catch (e: Exception) {
            null
        } finally {
            val s = scaled
            if (s != null && s !== frame && !s.isRecycled) {
                try { s.recycle() } catch (e: Exception) { }
            }
            if (!frame.isRecycled) {
                try { frame.recycle() } catch (e: Exception) { }
            }
        }
    }

    fun stop() {
        val p = pending
        pending = null
        try { p?.complete(null) } catch (e: Exception) { }
        dropCaches()
        try { virtualDisplay?.release() } catch (e: Exception) { }
        try { reader?.close() } catch (e: Exception) { }
        try { projection?.stop() } catch (e: Exception) { }
        try { thread?.quitSafely() } catch (e: Exception) { }
        virtualDisplay = null
        reader = null
        projection = null
        thread = null
        handler = null
    }
}

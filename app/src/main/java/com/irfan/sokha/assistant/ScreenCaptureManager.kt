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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream

/**
 * Optional MediaProjection screenshot source. It is only started when the user turns on
 * screenshot mode in Settings and gives consent. Frames are converted to a bitmap only at the
 * moment the AI asks for one, so idle cost stays low.
 */
object ScreenCaptureManager {
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    @Volatile
    private var pending: CompletableDeferred<Bitmap?>? = null

    val isActive: Boolean get() = projection != null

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
                    val bmp = try { imageToBitmap(image) } catch (e: Exception) { null }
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
        return Bitmap.createBitmap(raw, 0, 0, image.width, image.height)
    }

    /** Captures the current frame as a small JPEG (base64), or null when unavailable. */
    suspend fun captureJpegBase64(maxWidth: Int = 768, quality: Int = 60): String? {
        if (projection == null || reader == null) return null
        val d = CompletableDeferred<Bitmap?>()
        pending = d
        val bmp = withTimeoutOrNull(1800) { d.await() } ?: run { pending = null; null }
        val b = bmp ?: return null
        return try {
            val scale = maxWidth.toFloat() / b.width.toFloat()
            val scaled = if (scale < 1f) Bitmap.createScaledBitmap(b, maxWidth, (b.height * scale).toInt().coerceAtLeast(1), true) else b
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (e: Exception) {
            null
        }
    }

    fun stop() {
        val p = pending
        pending = null
        try { p?.complete(null) } catch (e: Exception) { }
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

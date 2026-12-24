package com.irfan.sokha.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Base64
import android.view.TextureView
import java.io.ByteArrayOutputStream

class CameraPreviewHelper(private val context: Context) {
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null

    fun startPreview(textureView: TextureView) {
        startBackgroundThread()
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val frontId = cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
        } ?: cm.cameraIdList.firstOrNull() ?: return
        cm.openCamera(frontId, object : CameraDevice.StateCallback() {
            override fun onOpened(camera: CameraDevice) {
                cameraDevice = camera
                createPreviewSession(camera, textureView)
            }
            override fun onDisconnected(camera: CameraDevice) { camera.close(); cameraDevice = null }
            override fun onError(camera: CameraDevice, error: Int) { camera.close(); cameraDevice = null }
        }, backgroundHandler)
    }

    private fun createPreviewSession(camera: CameraDevice, textureView: TextureView) {
        val surface = textureView.surfaceTexture ?: return
        surface.setDefaultBufferSize(640, 480)
        val previewSurface = android.view.Surface(surface)
        try {
            camera.createCaptureSession(listOf(previewSurface), object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    captureSession = session
                    val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                        addTarget(previewSurface)
                    }.build()
                    session.setRepeatingRequest(request, null, backgroundHandler)
                }
                override fun onConfigureFailed(session: CameraCaptureSession) { }
            }, backgroundHandler)
        } catch (e: Exception) { }
    }

    fun captureFrame(maxWidth: Int = 720): String? {
        val camera = cameraDevice ?: return null
        var result: String? = null
        val reader = ImageReader.newInstance(640, 480, ImageFormat.JPEG, 2)
        imageReader = reader
        val surface = reader.surface
        val captureCallback = object : CameraCaptureSession.CaptureCallback() { }
        try {
            val captureRequest = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                addTarget(surface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
            }.build()
            val deferred = java.util.concurrent.CompletableFuture<String?>()
            reader.setOnImageAvailableListener({ r ->
                val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val buffer = image.planes[0].buffer
                    val bytes = ByteArray(buffer.remaining())
                    buffer.get(bytes)
                    val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bmp != null) {
                        val w = maxWidth.coerceAtMost(bmp.width)
                        val scale = w.toFloat() / bmp.width
                        val scaled = if (scale < 1f) Bitmap.createScaledBitmap(bmp, w, (bmp.height * scale).toInt().coerceAtLeast(1), true) else bmp
                        val out = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
                        val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                        if (scaled !== bmp) scaled.recycle()
                        bmp.recycle()
                        deferred.complete(encoded)
                    } else {
                        deferred.complete(null)
                    }
                } catch (e: Exception) {
                    deferred.complete(null)
                } finally {
                    image.close()
                }
            }, backgroundHandler)
            captureSession?.capture(captureRequest, captureCallback, backgroundHandler)
            result = try { deferred.get(3, java.util.concurrent.TimeUnit.SECONDS) } catch (e: Exception) { null }
        } catch (e: Exception) { }
        try { reader.close() } catch (e: Exception) { }
        imageReader = null
        return result
    }

    fun stop() {
        try { captureSession?.close() } catch (e: Exception) { }
        captureSession = null
        try { cameraDevice?.close() } catch (e: Exception) { }
        cameraDevice = null
        try { imageReader?.close() } catch (e: Exception) { }
        imageReader = null
        stopBackgroundThread()
    }

    private fun startBackgroundThread() {
        backgroundThread = HandlerThread("CameraBackground").apply { start() }
        backgroundHandler = Handler(backgroundThread!!.looper)
    }

    private fun stopBackgroundThread() {
        try { backgroundThread?.quitSafely() } catch (e: Exception) { }
        try { backgroundThread?.join() } catch (e: Exception) { }
        backgroundThread = null
        backgroundHandler = null
    }
}

package com.irfan.sokha.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import com.irfan.sokha.R
import com.irfan.sokha.data.SokhaPrefs

class WorkOverlayService : Service() {

    companion object {
        @Volatile var instance: WorkOverlayService? = null
            private set

        fun show(context: Context) {
            val i = Intent(context, WorkOverlayService::class.java).apply { action = "SHOW" }
            context.startService(i)
        }

        fun hide(context: Context) {
            val i = Intent(context, WorkOverlayService::class.java).apply { action = "HIDE" }
            context.startService(i)
        }

        fun updateStep(step: String, progress: String) {
            instance?.updateStepText(step, progress)
        }
    }

    private var wm: WindowManager? = null
    private var root: View? = null
    private var lp: WindowManager.LayoutParams? = null
    private val prefs by lazy { SokhaPrefs(applicationContext) }
    private var cameraHelper: CameraPreviewHelper? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "HIDE" -> removeOverlay()
            else -> showOverlay()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        removeOverlay()
        super.onDestroy()
    }

    private fun showOverlay() {
        if (root != null) return
        val acc = SokhaAccessibilityService.instance
        val windowType = if (acc != null) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else if (Build.VERSION.SDK_INT >= 23 && Settings.canDrawOverlays(this)) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            return
        }
        try {
            wm = getSystemService(WINDOW_SERVICE) as WindowManager
            val inflater = LayoutInflater.from(this)
            val view = inflater.inflate(R.layout.work_overlay_popup, null)
            root = view

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                windowType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = prefs.popupX
                y = prefs.popupY
            }
            lp = params

            val avatar = view.findViewById<ImageView>(R.id.avatar)
            avatar.visibility = if (prefs.popupAvatarEnabled) View.VISIBLE else View.GONE

            // Button wiring
            val pauseResumeBtn = view.findViewById<Button>(R.id.btn_pause_resume)
            pauseResumeBtn.setOnClickListener {
                val jc = com.irfan.sokha.job.JobControl
                if (jc.isPaused()) {
                    jc.resume()
                    speakBn("চালিয়ে যাচ্ছি")
                    pauseResumeBtn.text = "থামাও"
                } else {
                    jc.pause()
                    speakBn("থামানো হয়েছে")
                    pauseResumeBtn.text = "চালিয়ে যাও"
                }
                updateOverlayState()
            }
            view.findViewById<Button>(R.id.btn_hand).setOnClickListener {
                val jc = com.irfan.sokha.job.JobControl
                jc.handOver()
                speakBn("তুমি ধরেছো, বললে চালিয়ে যাব")
                updateOverlayState()
            }
            view.findViewById<Button>(R.id.btn_stop).setOnClickListener {
                com.irfan.sokha.job.JobControl.stop()
                try { com.irfan.sokha.service.JobVoiceListener.stop() } catch (e: Exception) { }
                emergencyStop()
            }
            view.findViewById<Button>(R.id.btn_settings).setOnClickListener {
                try {
                    val i = Intent(this, com.irfan.sokha.MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        putExtra("open_settings", true)
                    }
                    startActivity(i)
                } catch (e: Exception) { }
            }
            view.findViewById<Button>(R.id.btn_big_stop).setOnClickListener {
                com.irfan.sokha.job.JobControl.stop()
                try { com.irfan.sokha.service.JobVoiceListener.stop() } catch (e: Exception) { }
                emergencyStop()
            }

            // Command box
            val cmdBox = view.findViewById<EditText>(R.id.mini_input)
            cmdBox.setOnEditorActionListener { _, _, _ ->
                val text = cmdBox.text.toString().trim()
                if (text.isNotEmpty()) {
                    cmdBox.setText("")
                    try { com.irfan.sokha.assistant.SokhaEngine.get(applicationContext).handleTextFromPopup(text) } catch (e: Exception) { }
                }
                true
            }

            // Camera preview (optional)
            val camView = view.findViewById<android.view.TextureView>(R.id.camera_preview)
            if (prefs.cameraEnabled && camView != null) {
                camView.visibility = View.VISIBLE
                val helper = CameraPreviewHelper(this)
                cameraHelper = helper
                camView.surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
                        helper.startPreview(camView)
                    }
                    override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, w: Int, h: Int) { }
                    override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean { helper.stop(); return true }
                    override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) { }
                }
            } else {
                camView?.visibility = View.GONE
            }

            val header = view.findViewById<View>(R.id.header)
            header.setOnTouchListener(object : View.OnTouchListener {
                private var startX = 0
                private var startY = 0
                private var downX = 0f
                private var downY = 0f
                private var moved = false

                override fun onTouch(v: View?, e: MotionEvent): Boolean {
                    val p = lp ?: return false
                    val w = wm ?: return false
                    when (e.action) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = p.x; startY = p.y; downX = e.rawX; downY = e.rawY; moved = false
                            return true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = e.rawX - downX
                            val dy = e.rawY - downY
                            if (kotlin.math.abs(dx) > 8 || kotlin.math.abs(dy) > 8) moved = true
                            if (moved) {
                                p.x = startX + dx.toInt()
                                p.y = startY + dy.toInt()
                                try { w.updateViewLayout(view, p) } catch (ex: Exception) { }
                            }
                            return true
                        }
                        MotionEvent.ACTION_UP -> {
                            if (moved) {
                                prefs.popupX = p.x
                                prefs.popupY = p.y
                            }
                            return true
                        }
                    }
                    return false
                }
            })

            wm?.addView(view, params)
        } catch (e: Exception) {
            root = null
        }
    }

    private fun removeOverlay() {
        val v = root ?: return
        root = null
        try { cameraHelper?.stop() } catch (e: Exception) { }
        cameraHelper = null
        try { wm?.removeView(v) } catch (e: Exception) { }
    }

    private fun updateStepText(step: String, progress: String) {
        val v = root ?: return
        try {
            v.findViewById<TextView>(R.id.step_line)?.text = step
            v.findViewById<TextView>(R.id.progress_line)?.text = progress
        } catch (e: Exception) { }
    }

    fun captureAndDescribe() {
        val helper = cameraHelper
        if (helper == null) {
            try { com.irfan.sokha.assistant.SokhaEngine.get(applicationContext).describeCameraFrame(null) } catch (e: Exception) { }
            return
        }
        Thread {
            val b64 = try { helper.captureFrame(720) } catch (e: Exception) { null }
            try { com.irfan.sokha.assistant.SokhaEngine.get(applicationContext).describeCameraFrame(b64) } catch (e: Exception) { }
        }.start()
    }

    private fun emergencyStop() {
        com.irfan.sokha.job.JobControl.stop()
        removeOverlay()
        speakBn("থামিয়ে দিলাম")
        try { com.irfan.sokha.service.WorkOverlayService.hide(this) } catch (e: Exception) { }
    }

    private fun speakBn(text: String) {
        try {
            val tts = android.speech.tts.TextToSpeech(this) { }
            tts.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "sokha_popup")
        } catch (e: Exception) { }
    }

    private fun updateOverlayState() {
        val v = root ?: return
        try {
            val jc = com.irfan.sokha.job.JobControl
            val status = v.findViewById<TextView>(R.id.status_line)
            status?.text = when {
                jc.isStopped() -> "বন্ধ"
                jc.isHandedOver() -> "তুমি ধরেছো"
                jc.isPaused() -> "থামানো হয়েছে"
                else -> "চলছে"
            }
            val pauseBtn = v.findViewById<Button>(R.id.btn_pause_resume)
            pauseBtn?.text = if (jc.isPaused() || jc.isHandedOver()) "চালিয়ে যাও" else "থামাও"
        } catch (e: Exception) { }
    }
}

package com.irfan.sokha

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.irfan.sokha.assistant.SokhaEngine
import com.irfan.sokha.ui.SokhaRoot
import com.irfan.sokha.ui.theme.SokhaTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_START_SESSION = "com.irfan.sokha.action.START_SESSION"
        const val ACTION_STOP_SESSION = "com.irfan.sokha.action.STOP_SESSION"
        const val ACTION_REQUEST_SCREEN_CAPTURE = "com.irfan.sokha.action.REQUEST_SCREEN_CAPTURE"
        const val EXTRA_COMMAND = "sokha_task_command"
    }

    private lateinit var engine: SokhaEngine
    private var pendingScreenCapturePermission = false

    private val projectionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (pendingScreenCapturePermission) {
            pendingScreenCapturePermission = false
            if (result.resultCode == RESULT_OK && result.data != null) {
                com.irfan.sokha.service.ScreenCaptureService.start(this, result.data)
                engine.addNotice("স্ক্রিন ক্যাপচার চালু হয়েছে।", "Screen capture is on.")
            } else {
                engine.addNotice("স্ক্রিন ক্যাপচারের অনুমতি দেওয়া হয়নি।", "Screen capture permission was not granted.")
            }
            return@registerForActivityResult
        }
        if (result.resultCode == RESULT_OK && result.data != null) {
            engine.startSession(result.data)
        } else {
            engine.startSession(null)
            engine.addNotice(
                "স্ক্রিন শেয়ারের অনুমতি দেওয়া হয়নি — সেশন স্ক্রিনশট ছাড়া চলবে।",
                "Screen sharing was not allowed — the session runs without screenshots."
            )
        }
    }

    private val micLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) requestSessionStart()
        else engine.addNotice("মাইক্রোফোনের অনুমতি ছাড়া সেশন শুরু করা যায় না।", "A session needs microphone permission.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        engine = SokhaEngine.get(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            SokhaTheme {
                SokhaRoot(engine = engine, onStartRequested = { requestSessionStart() })
            }
        }
        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        com.irfan.sokha.service.WakeWordService.appInForeground = true
    }

    override fun onStop() {
        com.irfan.sokha.service.WakeWordService.appInForeground = false
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_START_SESSION -> {
                val cmd = intent.getStringExtra(EXTRA_COMMAND)
                intent.action = null
                intent.removeExtra(EXTRA_COMMAND)
                if (!cmd.isNullOrBlank()) {
                    if (engine.state.value.sessionActive) {
                        engine.runExternalCommand(cmd)
                    } else {
                        engine.setStartupCommand(cmd)
                        // Timed tasks start right away; no screen-capture consent dialog in the way.
                        requestSessionStart(skipProjection = true)
                    }
                } else {
                    requestSessionStart()
                }
            }
            ACTION_STOP_SESSION -> {
                intent.action = null
                engine.stopSession(engine.tr("সেশন বন্ধ করা হয়েছে।", "Session stopped."))
            }
            ACTION_REQUEST_SCREEN_CAPTURE -> {
                intent.action = null
                requestScreenCapturePermission()
            }
        }
    }

    private fun requestScreenCapturePermission() {
        if (engine.prefs.screenshotEnabled) {
            pendingScreenCapturePermission = true
            try {
                val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                projectionLauncher.launch(mpm.createScreenCaptureIntent())
            } catch (e: Exception) {
                pendingScreenCapturePermission = false
                engine.addNotice("স্ক্রিন ক্যাপচার চালু করা যায়নি।", "Could not start screen capture.")
            }
        } else {
            engine.addNotice("আগে স্ক্রিনশট অপশন চালু করুন।", "Turn on the screenshot option first.")
        }
    }

    private fun requestSessionStart(skipProjection: Boolean = false) {
        if (engine.state.value.sessionActive) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (engine.prefs.screenshotEnabled && !skipProjection) {
            try {
                val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                projectionLauncher.launch(mpm.createScreenCaptureIntent())
            } catch (e: Exception) {
                engine.startSession(null)
            }
        } else {
            engine.startSession(null)
        }
    }
}

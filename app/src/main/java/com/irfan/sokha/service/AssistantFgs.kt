package com.irfan.sokha.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.irfan.sokha.MainActivity
import com.irfan.sokha.R
import com.irfan.sokha.assistant.SokhaEngine

/** Keeps the voice session alive and always shows a STOP action in the notification. */
class AssistantFgs : Service() {

    companion object {
        const val ACTION_START = "com.irfan.sokha.action.START"
        const val ACTION_STOP = "com.irfan.sokha.action.STOP"
        const val EXTRA_PROJECTION = "projection"
        const val EXTRA_WITH_PROJECTION = "with_projection"
        const val NOTIF_ID = 1001
        private const val CHANNEL_ID = "sokha_session"

        fun start(context: Context, projectionData: Intent?) {
            val i = Intent(context, AssistantFgs::class.java).setAction(ACTION_START)
            i.putExtra(EXTRA_WITH_PROJECTION, projectionData != null)
            if (projectionData != null) i.putExtra(EXTRA_PROJECTION, projectionData)
            ContextCompat.startForegroundService(context, i)
        }

        fun stop(context: Context) {
            // stopService always works, even from the background. onDestroy removes the notification.
            try {
                context.stopService(Intent(context, AssistantFgs::class.java))
            } catch (e: Exception) {
                // Service already gone: nothing to do.
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    private fun createChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(CHANNEL_ID, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
            ch.setShowBadge(false)
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, AssistantFgs::class.java).setAction(ACTION_STOP)
        val stopPi = PendingIntent.getService(this, 11, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val openIntent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val openPi = PendingIntent.getActivity(this, 12, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stopAction = NotificationCompat.Action.Builder(
            R.drawable.ic_stop,
            getString(R.string.stop),
            stopPi
        ).build()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setContentIntent(openPi)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(stopAction)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                SokhaEngine.get(this).stopRequestedFromNotification()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val withProjection = intent?.getBooleanExtra(EXTRA_WITH_PROJECTION, false) == true
                var started = false
                if (Build.VERSION.SDK_INT >= 29) {
                    val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    var types = if (Build.VERSION.SDK_INT >= 34) {
                        if (hasMic) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    } else {
                        if (hasMic) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
                    }
                    if (withProjection) types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                    started = try {
                        startForeground(NOTIF_ID, buildNotification(), types)
                        true
                    } catch (e: Exception) {
                        try {
                            val fallback = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
                            startForeground(NOTIF_ID, buildNotification(), fallback)
                            true
                        } catch (e2: Exception) {
                            false
                        }
                    }
                } else {
                    startForeground(NOTIF_ID, buildNotification())
                    started = true
                }
                if (!started) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (intent?.action == ACTION_START) {
                    val proj: Intent? = if (Build.VERSION.SDK_INT >= 33) {
                        intent.getParcelableExtra(EXTRA_PROJECTION, Intent::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(EXTRA_PROJECTION)
                    }
                    SokhaEngine.get(this).onForegroundStarted(proj)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= 33) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onDestroy() {
        stopForegroundCompat()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

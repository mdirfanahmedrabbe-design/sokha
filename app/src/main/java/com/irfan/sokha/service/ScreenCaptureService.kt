package com.irfan.sokha.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import com.irfan.sokha.assistant.ScreenCaptureManager

class ScreenCaptureService : Service() {

    companion object {
        private var consent: Intent? = null
        private const val CHANNEL_ID = "sokha_screencapture"
        private const val NOTIF_ID = 4243

        fun start(context: Context, consentData: Intent?) {
            consent = consentData
            val i = Intent(context, ScreenCaptureService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(i)
            else context.startService(i)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ScreenCaptureService::class.java))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIF_ID, notification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val c = consent
        if (c != null) {
            ScreenCaptureManager.start(applicationContext, c)
            consent = null
        }
        if (!ScreenCaptureManager.isActive) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        ScreenCaptureManager.stop()
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Sokha screen capture", NotificationManager.IMPORTANCE_LOW))
            }
        }
    }

    private fun notification(): Notification {
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        return b.setContentTitle("স্ক্রিন ক্যাপচার চালু")
            .setContentText("সখা প্রয়োজনে একটি স্ক্রিনশট নেবে।")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .build()
    }
}

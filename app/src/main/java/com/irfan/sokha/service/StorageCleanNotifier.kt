package com.irfan.sokha.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object StorageCleanNotifier {
    fun notify(context: Context, count: Int) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "sokha_storage_clean"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (nm.getNotificationChannel(channelId) == null) {
                nm.createNotificationChannel(NotificationChannel(channelId, "স্টোরেজ পরিষ্কার", NotificationManager.IMPORTANCE_LOW))
            }
        }
        val n = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            android.app.Notification.Builder(context, channelId)
        else android.app.Notification.Builder(context)
        n.setContentTitle("সখা: স্টোরেজ পরিষ্কার")
            .setContentText("পরিষ্কার করার জন্য $count টি আইটেম পাওয়া গেছে। অ্যাপে গিয়ে নিশ্চিত করুন।")
            .setSmallIcon(android.R.drawable.ic_menu_delete)
            .setAutoCancel(true)
            .build()
        nm.notify(9001, n.build())
    }
}
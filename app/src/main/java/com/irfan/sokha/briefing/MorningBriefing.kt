package com.irfan.sokha.briefing

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.irfan.sokha.MainActivity
import com.irfan.sokha.R
import com.irfan.sokha.battery.BatteryCare
import com.irfan.sokha.data.SokhaPrefs
import com.irfan.sokha.expense.ExpenseStore
import com.irfan.sokha.memory.MemoryStore
import com.irfan.sokha.schedule.ScheduleStore
import com.irfan.sokha.storage.StorageCleaner
import com.irfan.sokha.storage.StorageCleanerPolicy
import java.util.Calendar

object MorningBriefing {
    const val ACTION = "com.irfan.sokha.action.MORNING_BRIEFING"

    fun schedule(context: Context) {
        val app = context.applicationContext
        val prefs = SokhaPrefs(app)
        if (!prefs.briefingEnabled) { cancel(app); return }
        try {
            val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = pendingIntent(app)
            val trigger = nextTriggerMs(prefs.briefingHour, prefs.briefingMinute)
            try {
                if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
                } else {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
                }
            } catch (e: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            }
        } catch (e: Exception) { }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        try {
            val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pendingIntent(app))
        } catch (e: Exception) { }
    }

    fun rescheduleAll(context: Context) = schedule(context)

    private fun pendingIntent(context: Context): PendingIntent {
        val i = Intent(context, MorningBriefingReceiver::class.java).setAction(ACTION)
        return PendingIntent.getBroadcast(context, 9090, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun nextTriggerMs(hour: Int, minute: Int): Long {
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, hour)
        c.set(Calendar.MINUTE, minute)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    fun buildText(context: Context): String {
        val app = context.applicationContext
        val prefs = SokhaPrefs(app)
        val expenses = ExpenseStore(app).todayTotal()
        val reminders = try { ScheduleStore(app).tasks().filter { it.enabled }.map { it.labelBn.ifBlank { it.command } } } catch (e: Exception) { emptyList() }
        val tasks = try { MemoryStore(app).sessions().map { it.text }.takeLast(3) } catch (e: Exception) { emptyList() }
        val battery = BatteryCare(app).statusLine()
        val storage = StorageCleaner(app).totalBytes().let { StorageCleanerPolicy.formatBytes(it) }
        return BriefingPolicy.buildBriefing(reminders, tasks, expenses, battery, storage, prefs.language)
    }
}

class MorningBriefingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        try {
            val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channelId = "sokha_briefing"
            if (nm.getNotificationChannel(channelId) == null) {
                nm.createNotificationChannel(NotificationChannel(channelId, "সকালের ব্রিফিং", NotificationManager.IMPORTANCE_DEFAULT))
            }
            val text = MorningBriefingScheduler.buildText(app)
            val open = Intent(app, MainActivity::class.java).apply {
                action = MainActivity.ACTION_START_SESSION
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val pi = PendingIntent.getActivity(app, 9091, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(app, channelId)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(if (SokhaPrefs(app).language == "en") "Morning briefing" else "সকালের ব্রিফিং")
                .setContentText(text.take(100))
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            nm.notify(9092, n)
        } catch (e: Exception) { }
        MorningBriefingScheduler.schedule(app)
    }
}
typealias MorningBriefingScheduler = MorningBriefing

package com.irfan.sokha.schedule

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.irfan.sokha.MainActivity
import com.irfan.sokha.R
import com.irfan.sokha.data.SokhaPrefs
import java.util.concurrent.TimeUnit

/** Schedules timed tasks with AlarmManager (exact when allowed) plus a WorkManager backup. */
object ScheduleScheduler {
    const val ACTION_FIRE = "com.irfan.sokha.action.FIRE_SCHEDULED_TASK"
    const val EXTRA_TASK_ID = "task_id"
    private const val WORK_PREFIX = "sokha_task_"

    private fun alarmIntent(context: Context, taskId: String): PendingIntent {
        val i = Intent(context, ScheduleReceiver::class.java).setAction(ACTION_FIRE).putExtra(EXTRA_TASK_ID, taskId)
        return PendingIntent.getBroadcast(
            context,
            ("sokha_alarm_" + taskId).hashCode(),
            i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun canScheduleExact(context: Context): Boolean = try {
        if (Build.VERSION.SDK_INT < 31) true
        else (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
    } catch (e: Exception) {
        false
    }

    fun schedule(context: Context, task: ScheduleTask) {
        val app = context.applicationContext
        if (!task.enabled) {
            cancel(app, task.id)
            return
        }
        val now = System.currentTimeMillis()
        val trigger = if (task.triggerAtMs > now) task.triggerAtMs else now + 1000L
        try {
            val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = alarmIntent(app, task.id)
            val exact = canScheduleExact(app)
            try {
                if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            } catch (e: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            }
        } catch (e: Exception) {
            // AlarmManager failure is covered by the WorkManager backup below.
        }
        try {
            val delay = (trigger - now).coerceAtLeast(0L)
            val req = OneTimeWorkRequestBuilder<TaskFireWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(TaskFireWorker.KEY_TASK_ID to task.id))
                .addTag("sokha_task")
                .build()
            WorkManager.getInstance(app).enqueueUniqueWork(WORK_PREFIX + task.id, ExistingWorkPolicy.REPLACE, req)
        } catch (e: Exception) {
        }
    }

    fun cancel(context: Context, taskId: String) {
        val app = context.applicationContext
        try {
            val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(alarmIntent(app, taskId))
        } catch (e: Exception) {
        }
        try {
            WorkManager.getInstance(app).cancelUniqueWork(WORK_PREFIX + taskId)
        } catch (e: Exception) {
        }
    }

    /** Re-arms every enabled task. Called on boot and after a package update. */
    fun rescheduleAll(context: Context) {
        val app = context.applicationContext
        val store = ScheduleStore(app)
        val now = System.currentTimeMillis()
        for (t in store.tasks()) {
            if (!t.enabled) {
                cancel(app, t.id)
                continue
            }
            if (t.triggerAtMs <= now) {
                if (t.repeatDaily && t.hour in 0..23 && t.minute in 0..59) {
                    val next = ScheduleParser.nextDailyMs(t.hour, t.minute, now)
                    store.setTrigger(t.id, next)
                    schedule(app, t.copy(triggerAtMs = next))
                } else {
                    // A one-time task that was missed while the phone was off fires now.
                    TaskNotifier.fire(app, t.id)
                }
            } else {
                schedule(app, t)
            }
        }
    }
}

/** Shows the "সখা কাজ শুরু করুক?" notification and moves repeating tasks to their next time. */
object TaskNotifier {
    const val CHANNEL_ID = "sokha_tasks"

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(CHANNEL_ID, "সখা সময়সূচি", NotificationManager.IMPORTANCE_HIGH)
            ch.description = "সময়মতো কাজের নোটিফিকেশন"
            nm.createNotificationChannel(ch)
        }
    }

    /** Fires a task once (alarm and worker both call this; duplicates inside 45 s are ignored). */
    fun fire(context: Context, taskId: String) {
        val app = context.applicationContext
        val store = ScheduleStore(app)
        val task = store.markFiredIfDue(taskId, System.currentTimeMillis()) ?: return
        try {
            showNotification(app, task)
        } catch (e: Exception) {
            // If notifications are blocked the task still advances; nothing else to do here.
        }
        if (task.repeatDaily && task.enabled) {
            ScheduleScheduler.schedule(app, task)
        } else {
            ScheduleScheduler.cancel(app, task.id)
        }
    }

    private fun showNotification(context: Context, task: ScheduleTask) {
        ensureChannel(context)
        val en = try { SokhaPrefs(context).language == "en" } catch (e: Exception) { false }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val open = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_START_SESSION
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_COMMAND, task.command)
        }
        val pi = PendingIntent.getActivity(
            context,
            5000 + (task.id.hashCode() and 0xFFFF),
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = if (en) "Start this Sokha task?" else "সখা কাজ শুরু করুক?"
        val whenText = if (en) task.labelEn.ifBlank { task.labelBn } else task.labelBn.ifBlank { task.labelEn }
        val body = "$whenText — ${task.command}"
        val hint = if (en) {
            "Tap to open Sokha and start this task. On-screen actions need the phone unlocked and this tap, because Android blocks background screen control. Reminders and alarms still come on time."
        } else {
            "ট্যাপ করলে সখা খুলে এই কাজটি শুরু হবে। স্ক্রিনে কাজ করতে ফোন আনলক থাকতে হবে এবং এই নোটিফিকেশনে ট্যাপ করতে হবে, কারণ Android ব্যাকগ্রাউন্ড থেকে স্ক্রিন নিয়ন্ত্রণ আটকায়। রিমাইন্ডার ও অ্যালার্ম সময়মতো আসবে।"
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$body\n\n$hint"))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        val id = 3000 + (task.id.hashCode() and 0xFFFF)
        nm.notify(id, notification)
    }
}

/** AlarmManager target. */
class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(ScheduleScheduler.EXTRA_TASK_ID) ?: return
        try {
            TaskNotifier.fire(context.applicationContext, id)
        } catch (e: Exception) {
        }
    }
}

/** Re-arms alarms after a reboot, app update or clock/timezone change. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            -> try {
                ScheduleScheduler.rescheduleAll(context.applicationContext)
            } catch (e: Exception) {
            }
        }
    }
}

/** WorkManager backup when an exact alarm is delayed or blocked. */
class TaskFireWorker(appContext: Context, params: WorkerParameters) : Worker(appContext, params) {
    companion object {
        const val KEY_TASK_ID = "task_id"
    }

    override fun doWork(): Result {
        val id = inputData.getString(KEY_TASK_ID) ?: return Result.success()
        try {
            TaskNotifier.fire(applicationContext, id)
        } catch (e: Exception) {
        }
        return Result.success()
    }
}

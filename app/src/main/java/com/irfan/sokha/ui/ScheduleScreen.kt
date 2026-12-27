package com.irfan.sokha.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irfan.sokha.assistant.SokhaEngine
import com.irfan.sokha.schedule.ScheduleParser
import com.irfan.sokha.schedule.ScheduleScheduler
import com.irfan.sokha.schedule.TaskNotifier
import com.irfan.sokha.schedule.ScheduleTask
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ScheduleScreen(engine: SokhaEngine, lang: String, resumeTick: Int) {
    val context = LocalContext.current
    val store = engine.scheduleStore
    val tick by store.changes.collectAsState()
    val tasks = remember(tick) { store.tasks() }

    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    val notifOn = remember(resumeTick) { notificationsAllowed(context) }
    val exactOn = remember(resumeTick) { ScheduleScheduler.canScheduleExact(context) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = tr(lang, "শিডিউল", "Schedule"),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Text(
                    text = tr(
                        lang,
                        "সময়মতো কাজের কথা বলুন বা লিখুন:\n• “প্রতিদিন সকাল ৮টায় খবর পড়ো”\n• “৩টায় মাকে ফোন করো”\n• “১০ মিনিট পরে আমাকে মনে করাও”\n\nসময় হলে নোটিফিকেশন আসবে — “সখা কাজ শুরু করুক?”। নোটিফিকেশনে ট্যাপ করলে সখা খুলে সেশন শুরু হবে এবং সেই কাজটি করবে।\n\nগুরুত্বপূর্ণ: স্ক্রিনে কাজ করতে (যেমন অ্যাপ খোলা, ট্যাপ) ফোন আনলক থাকতে হবে এবং নোটিফিকেশনে ট্যাপ করতে হবে, কারণ Android নিরাপত্তার কারণে ব্যাকগ্রাউন্ড থেকে স্ক্রিন নিয়ন্ত্রণ আটকায়। রিমাইন্ডার ও অ্যালার্ম সময়মতো আসবে। ফোন বন্ধ করে চালু করলেও সময়সূচি টিকে থাকে।",
                        "Say or type a timed task:\n• “প্রতিদিন সকাল ৮টায় খবর পড়ো” (every day at 8 AM, read the news)\n• “৩টায় মাকে ফোন করো” (call Maa at 3 PM)\n• “১০ মিনিট পরে আমাকে মনে করাও” (remind me in 10 minutes)\n\nWhen the time comes you get a notification — “সখা কাজ শুরু করুক?” (Start this Sokha task?). Tapping it opens Sokha and starts the session with that command.\n\nImportant: on-screen actions (opening apps, tapping) need the phone unlocked and a tap on the notification, because Android blocks background screen control. Reminders and alarms still come on time. Tasks survive a reboot.",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
        if (!notifOn) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            text = tr(lang, "নোটিফিকেশনের অনুমতি নেই — সময় হলে খবর আসবে না।", "Notifications are off — timed tasks cannot alert you."),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 13.sp,
                        )
                        TextButton(onClick = {
                            if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else openNotificationSettings(context)
                        }) { Text(tr(lang, "অনুমতি দিন", "Allow notifications")) }
                    }
                }
            }
        }
        if (!exactOn) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            text = tr(
                                lang,
                                "সঠিক সময়ের অ্যালার্মের অনুমতি নেই — কাজগুলো কয়েক মিনিট দেরিতে হতে পারে।",
                                "Exact alarm permission is off — tasks may run a few minutes late."
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                        )
                        TextButton(onClick = {
                            try {
                                if (Build.VERSION.SDK_INT >= 31) {
                                    context.startActivity(
                                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                } else {
                                    openNotificationSettings(context)
                                }
                            } catch (e: Exception) {
                                try {
                                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                } catch (e2: Exception) {
                                }
                            }
                        }) { Text(tr(lang, "সঠিক অ্যালার্ম চালু করুন", "Allow exact alarms")) }
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it; error = "" },
                    label = { Text(tr(lang, "যেমন: প্রতিদিন সকাল ৮টায় খবর পড়ো", "e.g. প্রতিদিন সকাল ৮টায় খবর পড়ো")) },
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = {
                    val parsed = ScheduleParser.parse(input, System.currentTimeMillis())
                    if (parsed == null) {
                        error = tr(
                            lang,
                            "সময় বুঝতে পারিনি। সময় লিখুন যেমন “সকাল ৮টায়”, “৩টায়”, “১০ মিনিট পরে”।",
                            "I could not find a time. Use a time like “সকাল ৮টায়”, “৩টায়” or “১০ মিনিট পরে”."
                        )
                    } else {
                        val task = store.add(parsed)
                        if (task != null) {
                            ScheduleScheduler.schedule(context.applicationContext, task)
                            input = ""
                            error = ""
                        } else {
                            error = tr(lang, "সময়সূচি ভর্তি (সর্বোচ্চ ৫০টি)।", "The schedule is full (max 50).")
                        }
                    }
                }, shape = RoundedCornerShape(50)) { Text(tr(lang, "যোগ", "Add")) }
            }
            if (error.isNotBlank()) {
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        if (tasks.isEmpty()) {
            item {
                Text(
                    text = tr(lang, "এখনও কোনো সময়সূচি নেই।", "No scheduled tasks yet."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
        }
        items(tasks, key = { it.id }) { task ->
            TaskCard(
                task = task,
                lang = lang,
                onToggle = { enabled ->
                    val updated = store.setEnabled(task.id, enabled)
                    if (updated != null) {
                        if (enabled) ScheduleScheduler.schedule(context.applicationContext, updated)
                        else ScheduleScheduler.cancel(context.applicationContext, updated.id)
                    }
                },
                onDelete = {
                    store.delete(task.id)
                    ScheduleScheduler.cancel(context.applicationContext, task.id)
                },
            )
        }
    }
}

@Composable
private fun TaskCard(task: ScheduleTask, lang: String, onToggle: (Boolean) -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = (if (lang == "en") task.labelEn else task.labelBn).ifBlank { task.labelBn.ifBlank { task.labelEn } },
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = task.command,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                    )
                    Text(
                        text = if (task.repeatDaily) {
                            tr(lang, "পরবর্তী: ${fmt.format(Date(task.triggerAtMs))}", "Next: ${fmt.format(Date(task.triggerAtMs))}")
                        } else if (task.enabled) {
                            tr(lang, "সময়: ${fmt.format(Date(task.triggerAtMs))}", "At: ${fmt.format(Date(task.triggerAtMs))}")
                        } else {
                            tr(lang, "শেষ হয়েছে", "Finished")
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                }
                Switch(checked = task.enabled, onCheckedChange = onToggle)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = { TaskNotifier.fire(context.applicationContext, task.id) }) {
                    Text(tr(lang, "এখন চালাও", "Run now"), color = MaterialTheme.colorScheme.primary)
                }
                TextButton(onClick = onDelete) {
                    Text(tr(lang, "মুছুন", "Delete"), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

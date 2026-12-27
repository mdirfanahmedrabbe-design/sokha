package com.irfan.sokha.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irfan.sokha.assistant.SokhaEngine
import com.irfan.sokha.storage.StorageCleaner
import com.irfan.sokha.task.TaskEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(engine: SokhaEngine, lang: String, onNavigate: (String) -> Unit) {
    val ctx = LocalContext.current
    val tasks = remember { engine.taskJournal.list().sortedByDescending { it.atMs } }
    val todayTasks = remember { engine.taskJournal.today() }
    val last5 = remember { tasks.take(5) }
    val schedules = remember { engine.scheduleStore.tasks() }
    val todaySchedules = remember { schedules.filter { it.enabled } }
    val memoryCount = remember { engine.memoryStore.items().size }
    val storageBytes = remember { StorageCleaner(ctx).totalBytes() }
    val keyStatus = remember {
        val keys = engine.prefs.keys
        when {
            keys.isEmpty() -> tr(lang, "সেট করা নেই", "Not set")
            engine.prefs.hasUsableKey() -> tr(lang, "সেট করা আছে", "Set")
            else -> tr(lang, "দৈনিক সীমা পৌঁছেছে", "Daily limit reached")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = tr(lang, "ড্যাশবোর্ড", "Dashboard"),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        item { StatCard(tr(lang, "আজকের টাস্ক", "Today's tasks"), todayTasks.size.toString()) }
        item { StatCard(tr(lang, "স্মৃতি", "Memory"), memoryCount.toString()) }
        item { StatCard(tr(lang, "স্টোরেজ ব্যবহার", "Storage used"), formatBytes(storageBytes)) }
        item { StatCard(tr(lang, "জেমিনি কী", "Gemini key"), keyStatus) }

        item {
            Text(tr(lang, "আজকের শিডিউল", "Today's schedules"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }
        if (todaySchedules.isEmpty()) {
            item { Text(tr(lang, "কোনো শিডিউল নেই।", "No schedules."), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(todaySchedules) { s ->
                Text("• ${s.labelBn.ifBlank { s.command }}", fontSize = 13.sp)
            }
        }

        item {
            Text(tr(lang, "শেষ ৫টি ফলাফল", "Last 5 results"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }
        if (last5.isEmpty()) {
            item { Text(tr(lang, "কোনো ফলাফল নেই।", "No results yet."), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(last5) { t -> ResultRow(t, lang) }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(
                    "chat" to tr(lang, "চ্যাট", "Chat"),
                    "memory" to tr(lang, "স্মৃতি", "Memory"),
                    "schedule" to tr(lang, "শিডিউল", "Schedule"),
                    "task_log" to tr(lang, "টাস্ক লগ", "Task log"),
                    "settings" to tr(lang, "সেটিংস", "Settings"),
                    "help" to tr(lang, "সাহায্য", "Help"),
                ).forEach { (key, label) ->
                    OutlinedButton(onClick = { onNavigate(key) }) { Text(label) }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 14.sp)
            Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ResultRow(t: TaskEntry, lang: String) {
    val fmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp)) {
            Text(fmt.format(Date(t.atMs)), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(t.asked, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (t.result.isNotBlank()) Text(t.result.take(120), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun formatBytes(b: Long): String {
    if (b < 1024) return "$b B"
    val kb = b / 1024.0
    if (kb < 1024) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format("%.1f MB", mb)
    return String.format("%.1f GB", mb / 1024.0)
}

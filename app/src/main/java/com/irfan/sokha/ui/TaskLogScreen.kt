package com.irfan.sokha.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irfan.sokha.assistant.SokhaEngine
import com.irfan.sokha.task.TaskEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TaskLogScreen(engine: SokhaEngine, lang: String) {
    val journal = engine.taskJournal
    // TaskJournal has no change flow; read on composition.
    val tasks = remember { journal.list().sortedByDescending { it.atMs } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = tr(lang, "টাস্ক লগ", "Task log"),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        if (tasks.isEmpty()) {
            item {
                Text(
                    text = tr(lang, "এখনও কোনো টাস্ক নেই।", "No tasks yet."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
        }
        items(tasks, key = { it.id }) { t ->
            TaskLogCard(t, lang)
        }
    }
}

@Composable
private fun TaskLogCard(t: TaskEntry, lang: String) {
    val fmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text = fmt.format(Date(t.atMs)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
            Text(
                text = t.asked,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (t.plan.isNotBlank()) {
                Text(
                    text = tr(lang, "ধাপ: ${t.plan}", "Steps: ${t.plan}"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (t.result.isNotBlank()) {
                Text(
                    text = tr(lang, "ফল: ${t.result}", "Result: ${t.result}"),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (t.errors.isNotBlank()) {
                Text(
                    text = tr(lang, "সমস্যা: ${t.errors}", "Errors: ${t.errors}"),
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (t.cacheHit) {
                Text(
                    text = tr(lang, "ক্যাশ", "Cache"),
                    color = MaterialTheme.colorScheme.secondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Text(
                text = tr(lang, "অবস্থা: ${t.status.ifBlank { "—" }}", "Status: ${t.status.ifBlank { "—" }}"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irfan.sokha.assistant.SokhaEngine
import com.irfan.sokha.memory.MemoryEntry
import com.irfan.sokha.memory.MemoryPolicy
import com.irfan.sokha.memory.SessionSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MemoryScreen(engine: SokhaEngine, lang: String) {
    val store = engine.memoryStore
    val tick by store.changes.collectAsState()
    val items = remember(tick) { store.items() }
    val sessions = remember(tick) { store.sessions() }

    var input by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var editText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = tr(lang, "স্মৃতি", "Memory"),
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
                        "সখা আপনার কথা মনে রাখে — সবকিছু এই ফোনেই থাকে, কোনো সার্ভারে যায় না। প্রতিটি উত্তরের আগে শুধু দরকারি অংশটুকুই (হালকা মোডে সর্বোচ্চ ৮০০ অক্ষর) পাঠানো হয়।\n\nকথায় বলুন: “মনে রাখো আমার বোনের নাম রিতা”। এখানে দেখতে, এডিট করতে, পিন করতে আর মুছতে পারবেন। সর্বোচ্চ ${MemoryPolicy.MAX_MEMORIES}টি মেমরি ও ${MemoryPolicy.MAX_SESSIONS}টি সেশন সারাংশ রাখা হয়।\n\nচ্যাট ক্লিয়ার করলেও ব্যক্তিগত মেমরি (নাম, ফোন, রুটিন) থাকে।",
                        "Sokha remembers what you tell it — everything stays on this phone and never goes to a server. Before each reply only the relevant part (at most 800 characters in light mode) is sent. Say “মনে রাখো আমার বোনের নাম রিতা” to save a fact. You can see, edit, pin and delete memories here. Up to ${MemoryPolicy.MAX_MEMORIES} memories and ${MemoryPolicy.MAX_SESSIONS} session summaries are kept.\n\nClearing the chat keeps your personal facts (name, phone, routine).",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(tr(lang, "নতুন মেমরি (যেমন: আমার বোনের নাম রিতা)", "New memory (e.g. my sister's name is Rita)")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = {
                    if (input.isNotBlank()) {
                        store.add(input)
                        input = ""
                    }
                }) { Text(tr(lang, "যোগ", "Add")) }
            }
        }
        item {
            Text(
                text = tr(lang, "মেমরি (${items.size})", "Memories (${items.size})"),
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        if (items.isEmpty()) {
            item {
                Text(
                    text = tr(lang, "এখনও কোনো মেমরি নেই।", "No memories yet."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
        }
        items(items, key = { it.id }) { m ->
            MemoryCard(
                entry = m,
                lang = lang,
                editing = editingId == m.id,
                editText = editText,
                onEditText = { editText = it },
                onStartEdit = { editingId = m.id; editText = m.text },
                onCancelEdit = { editingId = null },
                onSaveEdit = {
                    if (editText.isNotBlank()) {
                        store.update(m.id, editText)
                        editingId = null
                    }
                },
                onTogglePin = { store.setPinned(m.id, !m.pinned) },
                onDelete = { store.delete(m.id) },
            )
        }
        item {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = tr(lang, "সেশন সারাংশ (${sessions.size})", "Session summaries (${sessions.size})"),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                if (sessions.isNotEmpty()) {
                    TextButton(onClick = { store.clearSessions() }) { Text(tr(lang, "সব মুছুন", "Clear all")) }
                }
            }
        }
        if (sessions.isEmpty()) {
            item {
                Text(
                    text = tr(lang, "সেশন শেষ হলে এখানে ছোট সারাংশ জমা হয় (শেষ ${MemoryPolicy.MAX_SESSIONS}টি)।", "A short summary is saved here when a session ends (last ${MemoryPolicy.MAX_SESSIONS})."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
        }
        items(sessions, key = { it.id }) { s -> SessionCard(s, lang, onDelete = { store.deleteSession(s.id) }) }
    }
}

@Composable
private fun MemoryCard(
    entry: MemoryEntry,
    lang: String,
    editing: Boolean,
    editText: String,
    onEditText: (String) -> Unit,
    onStartEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onSaveEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(12.dp)) {
            if (editing) {
                OutlinedTextField(
                    value = editText,
                    onValueChange = onEditText,
                    label = { Text(tr(lang, "মেমরি এডিট", "Edit memory")) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = onSaveEdit) { Text(tr(lang, "সেভ", "Save")) }
                    TextButton(onClick = onCancelEdit) { Text(tr(lang, "বাতিল", "Cancel")) }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = memoryCategoryLabel(entry.category, lang),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (entry.pinned) {
                        Text(
                            text = " · " + tr(lang, "পিন করা", "pinned"),
                            color = MaterialTheme.colorScheme.secondary,
                            fontSize = 11.sp,
                        )
                    }
                }
                Text(
                    text = entry.text,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = onTogglePin) {
                        Text(tr(lang, if (entry.pinned) "পিন তুলুন" else "পিন করুন", if (entry.pinned) "Unpin" else "Pin"))
                    }
                    TextButton(onClick = onStartEdit) { Text(tr(lang, "এডিট", "Edit")) }
                    TextButton(onClick = onDelete) {
                        Text(tr(lang, "মুছুন", "Delete"), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionCard(s: SessionSummary, lang: String, onDelete: () -> Unit) {
    val fmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text = fmt.format(Date(s.atMs)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
            Text(
                text = s.text,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
            TextButton(onClick = onDelete) {
                Text(tr(lang, "মুছুন", "Delete"), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private fun memoryCategoryLabel(category: String, lang: String): String = when (category) {
    MemoryPolicy.CATEGORY_PERSON -> tr(lang, "মানুষ", "People")
    MemoryPolicy.CATEGORY_APP -> tr(lang, "অ্যাপ", "Apps")
    MemoryPolicy.CATEGORY_HABIT -> tr(lang, "অভ্যাস", "Habits")
    else -> tr(lang, "সাধারণ", "General")
}

package com.irfan.sokha.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irfan.sokha.assistant.SokhaEngine
import com.irfan.sokha.instructions.StandingRule

@Composable
fun InstructionsScreen(engine: SokhaEngine, lang: String) {
    val store = engine.instructionStore
    val tick by store.changes.collectAsState()
    val rules = remember(tick) { store.rules() }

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
                text = tr(lang, "নির্দেশনা", "Standing instructions"),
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
                        "এগুলো হলো আপনার স্থায়ী নিয়ম। যে নিয়মগুলোর সুইচ চালু থাকবে, সখা প্রতিটি উত্তরের সময় সেগুলো সবসময় মেনে চলবে (জেমিনির নির্দেশে যোগ হয়)। নিচের উদাহরণগুলো নমুনা — সুইচ চালু করলেই কাজ করবে, আর আপনি নিজের নিয়মও লিখে যোগ করতে পারেন।",
                        "These are your standing rules. Every rule whose switch is on is always added to the AI instructions and followed in every reply. The examples below are ready to use — turn a switch on, or add your own rule.",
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
                    label = { Text(tr(lang, "নতুন নিয়ম (যেমন: সবসময় বাংলায় উত্তর দাও)", "New rule (e.g. Always reply in Bengali)")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = {
                    if (input.isNotBlank()) {
                        store.add(input, enabled = true)
                        input = ""
                    }
                }) { Text(tr(lang, "যোগ", "Add")) }
            }
        }
        if (rules.isEmpty()) {
            item {
                Text(
                    text = tr(lang, "কোনো নিয়ম নেই।", "No rules yet."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
        }
        items(rules, key = { it.id }) { rule ->
            RuleCard(
                rule = rule,
                lang = lang,
                editing = editingId == rule.id,
                editText = editText,
                onEditText = { editText = it },
                onStartEdit = { editingId = rule.id; editText = rule.text },
                onCancelEdit = { editingId = null },
                onSaveEdit = {
                    if (editText.isNotBlank()) {
                        store.update(rule.id, editText)
                        editingId = null
                    }
                },
                onToggle = { store.setEnabled(rule.id, it) },
                onDelete = { store.delete(rule.id) },
            )
        }
    }
}

@Composable
private fun RuleCard(
    rule: StandingRule,
    lang: String,
    editing: Boolean,
    editText: String,
    onEditText: (String) -> Unit,
    onStartEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onSaveEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(12.dp)) {
            if (editing) {
                OutlinedTextField(
                    value = editText,
                    onValueChange = onEditText,
                    label = { Text(tr(lang, "নিয়ম এডিট", "Edit rule")) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                    Button(onClick = onSaveEdit) { Text(tr(lang, "সেভ", "Save")) }
                    TextButton(onClick = onCancelEdit) { Text(tr(lang, "বাতিল", "Cancel")) }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = rule.text,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                        )
                        if (rule.builtIn) {
                            Text(
                                text = tr(lang, "নমুনা নিয়ম", "Example rule"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    Switch(checked = rule.enabled, onCheckedChange = onToggle)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = onStartEdit) { Text(tr(lang, "এডিট", "Edit")) }
                    TextButton(onClick = onDelete) {
                        Text(tr(lang, "মুছুন", "Delete"), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

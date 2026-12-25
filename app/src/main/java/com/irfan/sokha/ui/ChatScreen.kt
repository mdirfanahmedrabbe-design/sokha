package com.irfan.sokha.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import com.irfan.sokha.agent.TeamResult
import com.irfan.sokha.assistant.ChatMessage
import com.irfan.sokha.assistant.Phase
import com.irfan.sokha.assistant.Role
import com.irfan.sokha.assistant.SokhaEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatScreen(
    engine: SokhaEngine,
    state: com.irfan.sokha.assistant.AssistantUiState,
    prefs: com.irfan.sokha.data.SokhaPrefs,
    lang: String,
    resumeTick: Int,
    onStartRequested: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    val green = Color(0xFFDCEFD8)
    val grey = Color(0xFFECECEC)
    var input by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var wasListening by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val lastTeam by engine.lastTeamResult.collectAsState()

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }
    LaunchedEffect(state.partial) {
        if (state.phase == Phase.LISTENING && state.partial.isNotBlank()) input = state.partial
    }
    LaunchedEffect(state.phase) {
        if (state.phase == Phase.LISTENING) wasListening = true
        if (state.phase == Phase.IDLE && wasListening) {
            wasListening = false
            input = ""
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Filled.Menu, contentDescription = null)
            }
            Text(
                text = "সখা",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            if (!state.sessionActive) {
                TextButton(onClick = { engine.startSession(null); onStartRequested() }) {
                    Text(tr(lang, "শুরু", "Start"))
                }
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                listOf(
                    "memory" to tr(lang, "মেমরি", "Memory"),
                    "instructions" to tr(lang, "নির্দেশনা", "Rules"),
                    "schedule" to tr(lang, "সময়সূচি", "Schedule"),
                    "apps" to tr(lang, "অ্যাপ", "Apps"),
                    "vault" to tr(lang, "ভল্ট", "Vault"),
                    "app_permissions" to tr(lang, "অ্যাপ অনুমতি", "App permissions"),
                    "keys" to tr(lang, "কী", "Keys"),
                    "settings" to tr(lang, "সেটিংস", "Settings"),
                    "help" to tr(lang, "সাহায্য", "Help"),
                ).forEach { (key, label) ->
                    DropdownMenuItem(text = { Text(label) }, onClick = { menuExpanded = false; onNavigate(key) })
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.messages.isEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = tr(lang, "স্বাগতম! আমি সখা।", "Welcome! I am Sokha."),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = tr(lang, "মাইক বোতামে ট্যাপ করে বলুন, বা নিচে লিখুন।", "Tap the mic button to speak, or type below."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("🔊", fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = tr(lang, "শুনছি — বাংলা বা ইংরেজিতে বলুন", "Listening — speak in Bengali or English"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }
            items(state.messages, key = { it.id }) { m ->
                ChatBubble(m, lang, green, grey)
            }
            if (lastTeam != null) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp)) {
                            Text(tr(lang, "টিম কাজ", "Team task"), fontWeight = FontWeight.Bold)
                            Text(lastTeam!!.finalAnswer, fontSize = 14.sp)
                            if (lastTeam!!.missing.isNotEmpty()) Text(tr(lang, "বাদ: " + lastTeam!!.missing.joinToString(", "), "Missing: " + lastTeam!!.missing.joinToString(", ")), fontSize = 12.sp)
                            Text(tr(lang, "এজেন্ট: " + lastTeam!!.agents.joinToString(", ") { it.nameBn }, "Agents: " + lastTeam!!.agents.joinToString(", ") { it.nameBn }), fontSize = 12.sp)
                        }
                    }
                }
            }
            if (state.sessionActive) {
                item {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.weight(1f)) {
                            TextButton(onClick = { engine.runExternalCommand("ভিডিও কাটো") }) { Text(tr(lang, "ভিডিও এডিট", "Video edit")) }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.weight(1f)) {
                            TextButton(onClick = { engine.runExternalCommand("ম্যাক্রো তালিকা") }) { Text(tr(lang, "ম্যাক্রো তালিকা", "Macro list")) }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.weight(1f)) {
                            TextButton(onClick = { engine.runExternalCommand("কল") }) { Text(tr(lang, "কল", "Call")) }
                        }
                    }
                }
            }
            if (state.thinking) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(10.dp)) {
                            Text(tr(lang, "ভাবছি…", "Thinking…"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            if (state.planText.isNotBlank()) {
                                var expanded by remember { mutableStateOf(false) }
                                Text(
                                    text = if (expanded) state.planText else state.planText.take(80) + if (state.planText.length > 80) "…" else "",
                                    fontSize = 12.sp,
                                    modifier = Modifier.clickable { expanded = !expanded }.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
            if (state.step > 0) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Text(
                            text = tr(lang, "ধাপ ${state.step}/${state.stepTotal}", "Step ${state.step}/${state.stepTotal}"),
                            modifier = Modifier.padding(10.dp),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            if (state.videoProgress.isNotBlank()) {
                item {
                    Text(
                        text = state.videoProgress,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }
            if (state.pendingConfirm != null) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Column(Modifier.padding(10.dp)) {
                            Text(state.pendingConfirm!!.prompt, fontSize = 13.sp)
                            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { engine.confirmPending(true) }) { Text(tr(lang, "হ্যাঁ", "Yes")) }
                                TextButton(onClick = { engine.confirmPending(false) }) { Text(tr(lang, "না", "No")) }
                            }
                        }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Filled.Add, contentDescription = null)
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(tr(lang, "লিখুন বা বলুন…", "Type or speak…")) },
                singleLine = false,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
            )
            IconButton(onClick = {
                if (!state.sessionActive) {
                    engine.setStartupCommand(null)
                    engine.startSession(null)
                }
                engine.toggleMic()
            }) {
                Text("🎤")
            }
            IconButton(onClick = {
                val t = input.trim()
                if (t.isEmpty()) return@IconButton
                input = ""
                if (engine.isBusy()) {
                    val low = t.lowercase()
                    if (low.contains("থামাও") || low.contains("stop") || low.contains("বাতিল") || low.contains("cancel") || low.contains("দ্রুত") || low.contains("fast")) {
                        engine.handleJobControlCommand(t)
                    } else {
                        engine.queueCommand(t)
                    }
                } else if (!state.sessionActive) {
                    engine.setStartupCommand(t)
                    engine.startSession(null)
                } else {
                    engine.runExternalCommand(t)
                }
            }) {
                Icon(Icons.Filled.Send, contentDescription = null)
            }
        }
    }
}

@Composable
private fun ChatBubble(m: ChatMessage, lang: String, green: Color, grey: Color) {
    val isUser = m.role == Role.USER
    val isSokha = m.role == Role.SOKHA
    val align = if (isUser) Arrangement.End else Arrangement.Start
    val bubbleColor = when {
        isUser -> MaterialTheme.colorScheme.primaryContainer
        isSokha -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val time = remember(m.timestampMs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(m.timestampMs))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = align) {
        Card(
            colors = CardDefaults.cardColors(containerColor = bubbleColor),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(0.82f),
        ) {
            Column(Modifier.padding(10.dp)) {
                Text(
                    text = m.text,
                    fontSize = 14.sp,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                )
                if (m.detail.isNotBlank()) {
                    var expanded by remember { mutableStateOf(false) }
                    Text(
                        text = if (expanded) m.detail else m.detail.take(60) + if (m.detail.length > 60) "…" else "",
                        fontSize = 11.sp,
                        color = Color.Gray,
                        modifier = Modifier.clickable { expanded = !expanded }.padding(top = 4.dp),
                    )
                }
                Text(text = time, fontSize = 10.sp, color = Color.Gray, modifier = Modifier.align(Alignment.End))
            }
        }
    }
}
package com.irfan.sokha.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.lightColorScheme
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
    val lightScheme = lightColorScheme(
        primary = Color(0xFF7DD3A8),
        onPrimary = Color(0xFF06281A),
        primaryContainer = Color(0xFFDCEDD9),
        onPrimaryContainer = Color(0xFF1A1A1A),
        secondary = Color(0xFF5DB88A),
        onSecondary = Color(0xFF06281A),
        secondaryContainer = Color(0xFFE8F0E8),
        onSecondaryContainer = Color(0xFF1A1A1A),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF1A1A1A),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1A1A1A),
        surfaceVariant = Color(0xFFF2F5F3),
        onSurfaceVariant = Color(0xFF1A1A1A),
        outline = Color(0xFFD8D8D8),
        error = Color(0xFFB00020),
    )
    val greyText = Color(0xFF9E9E9E)
    val darkText = Color(0xFF1A1A1A)
    var inputState by rememberSaveable(stateSaver = ChatInputStateSaver) { mutableStateOf(ChatInputState()) }
    val input = inputState.text
    var menuExpanded by remember { mutableStateOf(false) }
    var wasListening by rememberSaveable { mutableStateOf(false) }
    var inputFocused by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val lastTeam by engine.lastTeamResult.collectAsState()

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }
    LaunchedEffect(inputFocused) {
        if (inputFocused && state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }
    LaunchedEffect(state.partial) {
        inputState = inputState.partialReceived(state.partial, state.phase == Phase.LISTENING)
    }
    LaunchedEffect(state.phase) {
        val (newState, newWasListening) = inputState.phaseChanged(state.phase, wasListening)
        inputState = newState
        wasListening = newWasListening
    }

    MaterialTheme(colorScheme = lightScheme) {
        Column(Modifier.fillMaxSize().background(Color(0xFFFFFFFF))) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Filled.Menu, contentDescription = null, tint = darkText)
                }
                Text(
                    text = "সখা",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = darkText,
                    modifier = Modifier.weight(1f),
                )
                if (!state.sessionActive) {
                    TextButton(onClick = { engine.startSession(null); onStartRequested() }) {
                        Text(tr(lang, "শুরু", "Start"), color = Color(0xFF2E7D5A))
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
                        DropdownMenuItem(text = { Text(label, color = darkText) }, onClick = { menuExpanded = false; onNavigate(key) })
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
                                color = darkText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = tr(lang, "মাইক বোতামে ট্যাপ করে বলুন, বা নিচে লিখুন।", "Tap the mic button to speak, or type below."),
                                color = greyText,
                                fontSize = 14.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("🔊", fontSize = 16.sp, color = Color(0xFF2E7D5A))
                                Text(
                                    text = tr(lang, "শুনছি — বাংলা বা ইংরেজিতে বলুন", "Listening — speak in Bengali or English"),
                                    color = greyText,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    }
                }
                items(state.messages, key = { it.id }) { m ->
                    ChatBubble(m, lang)
                }
                if (lastTeam != null) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF2F5F3)), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp)) {
                                Text(tr(lang, "টিম কাজ", "Team task"), fontWeight = FontWeight.Bold, color = darkText)
                                Text(lastTeam!!.finalAnswer, fontSize = 14.sp, color = darkText)
                                if (lastTeam!!.missing.isNotEmpty()) Text(tr(lang, "বাদ: " + lastTeam!!.missing.joinToString(","), "Missing: " + lastTeam!!.missing.joinToString(",")), fontSize = 12.sp, color = greyText)
                                Text(tr(lang, "এজেন্ট: " + lastTeam!!.agents.joinToString(", ") { it.nameBn }, "Agents: " + lastTeam!!.agents.joinToString(", ") { it.nameBn }), fontSize = 12.sp, color = greyText)
                            }
                        }
                    }
                }
                if (state.sessionActive) {
                    item {
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF2F5F3)), modifier = Modifier.weight(1f)) {
                                TextButton(onClick = { engine.runExternalCommand("ভিডিও কাটো") }) { Text(tr(lang, "ভিডিও এডিট", "Video edit"), color = darkText) }
                            }
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF2F5F3)), modifier = Modifier.weight(1f)) {
                                TextButton(onClick = { engine.runExternalCommand("ম্যাক্রো তালিকা") }) { Text(tr(lang, "ম্যাক্রো তালিকা", "Macro list"), color = darkText) }
                            }
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF2F5F3)), modifier = Modifier.weight(1f)) {
                                TextButton(onClick = { engine.runExternalCommand("কল") }) { Text(tr(lang, "কল", "Call"), color = darkText) }
                            }
                        }
                    }
                }
                if (state.thinking) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF2F5F3))) {
                            Column(Modifier.padding(10.dp)) {
                                Text(tr(lang, "ভাবছি…", "Thinking…"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = darkText)
                                if (state.planText.isNotBlank()) {
                                    var expanded by remember { mutableStateOf(false) }
                                    Text(
                                        text = if (expanded) state.planText else state.planText.take(80) + if (state.planText.length > 80) "…" else "",
                                        fontSize = 12.sp,
                                        color = greyText,
                                        modifier = Modifier.clickable { expanded = !expanded }.padding(top = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                if (state.step > 0) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFDCEDD9))) {
                            Text(
                                text = tr(lang, "ধাপ ${state.step}/${state.stepTotal}", "Step ${state.step}/${state.stepTotal}"),
                                modifier = Modifier.padding(10.dp),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = darkText,
                            )
                        }
                    }
                }
                if (state.videoProgress.isNotBlank()) {
                    item {
                        Text(
                            text = state.videoProgress,
                            color = Color(0xFF2E7D5A),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                }
                if (state.pendingConfirm != null) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F0E8))) {
                            Column(Modifier.padding(10.dp)) {
                                Text(state.pendingConfirm!!.prompt, fontSize = 13.sp, color = darkText)
                                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { engine.confirmPending(true) }) { Text(tr(lang, "হ্যাঁ", "Yes"), color = Color(0xFF2E7D5A)) }
                                    TextButton(onClick = { engine.confirmPending(false) }) { Text(tr(lang, "না", "No"), color = greyText) }
                                }
                            }
                        }
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xFFFFFFFF),
                    border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
                    shadowElevation = 4.dp,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = darkText)
                        }
                        OutlinedTextField(
                            value = input,
                            onValueChange = { inputState = inputState.typed(it) },
                            modifier = Modifier
                                .weight(1f)
                                .onFocusChanged { inputFocused = it.isFocused },
                            placeholder = { Text("মেসেজ লিখুন", color = greyText) },
                            singleLine = false,
                            shape = RoundedCornerShape(28.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                cursorColor = Color(0xFF2E7D5A),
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
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color(0xFF7DD3A8), CircleShape)
                        .clickable {
                            val t = input.trim()
                            if (t.isEmpty()) return@clickable
                            inputState = inputState.sent()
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
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.thinking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(Icons.Filled.Send, contentDescription = null, tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(m: ChatMessage, lang: String) {
    val isUser = m.role == Role.USER
    val isSokha = m.role == Role.SOKHA
    val darkText = Color(0xFF1A1A1A)
    val greyText = Color(0xFF9E9E9E)
    val bubbleColor = if (isUser) Color(0xFFDCEDD9) else Color(0xFFF2F5F3)
    val time = remember(m.timestampMs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(m.timestampMs))
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        if (isSokha) {
            Text(
                text = "সখা",
                fontSize = 11.sp,
                color = greyText,
                modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
            )
        }
        Surface(
            color = bubbleColor,
            shape = RoundedCornerShape(18.dp),
            border = if (!isUser) BorderStroke(0.5.dp, Color(0xFFE0E0E0)) else null,
            modifier = Modifier.fillMaxWidth(0.82f),
        ) {
            SelectionContainer {
                Column(Modifier.padding(10.dp)) {
                    Text(
                        text = m.text,
                        fontSize = 14.sp,
                        color = darkText,
                    )
                    if (m.detail.isNotBlank()) {
                        var expanded by remember { mutableStateOf(false) }
                        Text(
                            text = if (expanded) m.detail else m.detail.take(60) + if (m.detail.length > 60) "…" else "",
                            fontSize = 11.sp,
                            color = greyText,
                            modifier = Modifier.clickable { expanded = !expanded }.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
        Text(
            text = time,
            fontSize = 10.sp,
            color = greyText,
            modifier = Modifier.padding(top = 2.dp, end = 4.dp),
        )
    }
}

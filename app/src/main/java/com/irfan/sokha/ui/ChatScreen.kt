package com.irfan.sokha.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.saveable.rememberSaveable
import com.irfan.sokha.R
import com.irfan.sokha.agent.TeamResult
import com.irfan.sokha.assistant.ChatMessage
import com.irfan.sokha.assistant.Phase
import com.irfan.sokha.assistant.Role
import com.irfan.sokha.assistant.SokhaEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ChatBg = Color(0xFF1B1F1C)
private val ChatText = Color(0xFFE8ECE9)
private val ChatGrey = Color(0xFF9E9E9E)
private val AssistantBubble = Color(0xFF33383A)
private val UserBubble = Color(0xFF6CAE4A)
private val DarkPill = Color(0xFF2C312E)
private val Green = Color(0xFF6CAE4A)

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

    Column(Modifier.fillMaxSize().background(ChatBg)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Filled.Menu, contentDescription = null, tint = ChatText)
            }
            Text(
                text = "সখা",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = ChatText,
                modifier = Modifier.weight(1f),
            )
            if (!state.sessionActive) {
                TextButton(onClick = { engine.startSession(null); onStartRequested() }) {
                    Text(tr(lang, "শুরু", "Start"), color = Green)
                }
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                listOf(
                    "dashboard" to tr(lang, "ড্যাশবোর্ড", "Dashboard"),
                    "memory" to tr(lang, "স্মৃতি", "Memory"),
                    "instructions" to tr(lang, "নির্দেশনা", "Rules"),
                    "schedule" to tr(lang, "শিডিউল", "Schedule"),
                    "task_log" to tr(lang, "টাস্ক লগ", "Task log"),
                    "apps" to tr(lang, "অ্যাপ", "Apps"),
                    "vault" to tr(lang, "ভল্ট", "Vault"),
                    "app_permissions" to tr(lang, "অ্যাপ অনুমতি", "App permissions"),
                    "keys" to tr(lang, "কী", "Keys"),
                    "settings" to tr(lang, "সেটিংস", "Settings"),
                    "help" to tr(lang, "সাহায্য", "Help"),
                ).forEach { (key, label) ->
                    DropdownMenuItem(text = { Text(label, color = ChatText) }, onClick = { menuExpanded = false; onNavigate(key) })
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
                            color = ChatText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = tr(lang, "মাইক বোতামে ট্যাপ করে বলুন, বা নিচে লিখুন।", "Tap the mic button to speak, or type below."),
                            color = ChatGrey,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            itemsIndexed(state.messages, key = { _, m -> m.id }) { index, m ->
                val read = m.role == Role.USER && state.messages.drop(index + 1).any { it.role == Role.SOKHA }
                ChatBubble(m, lang, read)
            }
            if (lastTeam != null) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = AssistantBubble), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp)) {
                            Text(tr(lang, "টিম কাজ", "Team task"), fontWeight = FontWeight.Bold, color = ChatText)
                            Text(lastTeam!!.finalAnswer, fontSize = 14.sp, color = ChatText)
                        }
                    }
                }
            }
            if (state.sessionActive) {
                item {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            tr(lang, "ভিডিও এডিট", "Video edit") to "ভিডিও কাটো",
                            tr(lang, "ম্যাক্রো তালিকা", "Macro list") to "ম্যাক্রো তালিকা",
                            tr(lang, "কল", "Call") to "কল",
                        ).forEach { (label, cmd) ->
                            Surface(
                                color = AssistantBubble,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).clickable { engine.runExternalCommand(cmd) },
                            ) {
                                Text(label, color = ChatText, fontSize = 12.sp, modifier = Modifier.padding(8.dp), textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
            if (state.thinking) {
                item {
                    Surface(color = AssistantBubble, shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.padding(10.dp)) {
                            Text(tr(lang, "ভাবছি…", "Thinking…"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ChatText)
                            if (state.planText.isNotBlank()) {
                                var expanded by remember { mutableStateOf(false) }
                                Text(
                                    text = if (expanded) state.planText else state.planText.take(80) + if (state.planText.length > 80) "…" else "",
                                    fontSize = 12.sp,
                                    color = ChatGrey,
                                    modifier = Modifier.clickable { expanded = !expanded }.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
            if (state.step > 0) {
                item {
                    Surface(color = Color(0xFF1C4A35), shape = RoundedCornerShape(12.dp)) {
                        Text(
                            text = tr(lang, "ধাপ ${state.step}/${state.stepTotal}", "Step ${state.step}/${state.stepTotal}"),
                            modifier = Modifier.padding(10.dp),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ChatText,
                        )
                    }
                }
            }
            if (state.videoProgress.isNotBlank()) {
                item {
                    Text(
                        text = state.videoProgress,
                        color = Green,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }
            if (state.pendingConfirm != null) {
                item {
                    Surface(color = Color(0xFF1C4A35), shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.padding(10.dp)) {
                            Text(state.pendingConfirm!!.prompt, fontSize = 13.sp, color = ChatText)
                            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { engine.confirmPending(true) }) { Text(tr(lang, "হ্যাঁ", "Yes"), color = Green) }
                                TextButton(onClick = { engine.confirmPending(false) }) { Text(tr(lang, "না", "No"), color = ChatGrey) }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(4.dp)) }
        }
        // Input bar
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
                color = DarkPill,
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = ChatGrey)
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { inputState = inputState.typed(it) },
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { inputFocused = it.isFocused },
                        placeholder = { Text("মেসেজ লিখুন", color = ChatGrey) },
                        singleLine = false,
                        shape = RoundedCornerShape(28.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            cursorColor = Green,
                            focusedTextColor = ChatText,
                            unfocusedTextColor = ChatText,
                        ),
                    )
                    if (input.trim().isEmpty()) {
                        IconButton(onClick = {
                            if (!state.sessionActive) {
                                engine.setStartupCommand(null)
                                engine.startSession(null)
                            }
                            engine.toggleMic()
                        }) {
                            Icon(painter = painterResource(id = R.drawable.ic_mic), contentDescription = null, tint = ChatGrey)
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Green)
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
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null, tint = Color.White)
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(m: ChatMessage, lang: String, read: Boolean) {
    val isUser = m.role == Role.USER
    val isSokha = m.role == Role.SOKHA
    val bubbleColor = if (isUser) UserBubble else AssistantBubble
    val time = remember(m.timestampMs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(m.timestampMs))
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        if (isSokha) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Image(
                    painter = painterResource(id = R.drawable.ic_sokha_avatar),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = "সখা",
                    fontSize = 11.sp,
                    color = ChatGrey,
                )
            }
            Spacer(Modifier.height(2.dp))
        }
        Surface(
            color = bubbleColor,
            shape = if (isUser) RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp) else RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
            modifier = Modifier.fillMaxWidth(0.82f),
        ) {
            SelectionContainer {
                Column(Modifier.padding(10.dp)) {
                    Text(
                        text = m.text,
                        fontSize = 14.sp,
                        color = ChatText,
                    )
                    if (m.detail.isNotBlank()) {
                        var expanded by remember { mutableStateOf(false) }
                        Text(
                            text = if (expanded) m.detail else m.detail.take(60) + if (m.detail.length > 60) "…" else "",
                            fontSize = 11.sp,
                            color = ChatGrey,
                            modifier = Modifier.clickable { expanded = !expanded }.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
        if (isUser && read) {
            Text(
                text = "পঠিত",
                fontSize = 10.sp,
                color = ChatGrey,
                modifier = Modifier.padding(top = 2.dp, end = 4.dp),
            )
        } else {
            Text(
                text = time,
                fontSize = 10.sp,
                color = ChatGrey,
                modifier = Modifier.padding(top = 2.dp, end = 4.dp),
            )
        }
    }
}

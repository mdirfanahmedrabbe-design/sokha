package com.irfan.sokha.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irfan.sokha.R
import com.irfan.sokha.assistant.AgentLoopPolicy
import com.irfan.sokha.assistant.AssistantUiState
import com.irfan.sokha.assistant.ChatMessage
import com.irfan.sokha.assistant.OfflineCommandParser
import com.irfan.sokha.assistant.Phase
import com.irfan.sokha.assistant.Role
import com.irfan.sokha.assistant.SokhaEngine
import com.irfan.sokha.data.SokhaPrefs

@Composable
fun HomeScreen(
    engine: SokhaEngine,
    state: AssistantUiState,
    prefs: SokhaPrefs,
    lang: String,
    resumeTick: Int,
    onStartRequested: () -> Unit,
    onOpenOnboarding: () -> Unit,
) {
    val accessibilityOn = remember(resumeTick) { isAccessibilityOn() }
    val listState = rememberLazyListState()

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            try { listState.animateScrollToItem(state.messages.size - 1) } catch (e: Exception) { }
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = tr(lang, "সখা", "Sokha"),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(10.dp))
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(50)) {
                Text(
                    text = engine.modeLabel(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { prefs.language = if (lang == "bn") "en" else "bn" }) {
                Text(if (lang == "bn") "English" else "বাংলা")
            }
        }

        if (!accessibilityOn) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = tr(lang, "‘সখা কন্ট্রোলস’ অ্যাক্সেসিবিলিটি সার্ভিস বন্ধ আছে। স্ক্রিন পড়া ও নিয়ন্ত্রণ কাজ করবে না।", "‘Sokha Controls’ accessibility service is off. Screen reading and control will not work."),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onOpenOnboarding) { Text(tr(lang, "চালু করুন", "Turn on")) }
                }
            }
        }

        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (state.messages.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = tr(
                            lang,
                            "মাইক বোতামে ট্যাপ করুন, তারপর বাংলা বা ইংরেজিতে বলুন।\n\nযেমন: “ইউটিউব খোলো”, “নিচে স্ক্রল করো”, “কয়টা বাজে”, “সেটিংস এ ক্লিক করো”।",
                            "Tap the mic button, then speak in Bengali or English.\n\nFor example: “Open YouTube”, “Scroll down”, “What time is it”, “Tap Settings”."
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 10.dp),
                ) {
                    items(state.messages, key = { it.id }) { m -> MessageBubble(m) }
                }
            }
        }

        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (state.partial.isNotBlank()) {
                Text(
                    text = "“${state.partial}”",
                    color = MaterialTheme.colorScheme.secondary,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            if (state.pendingConfirm != null) {
                ConfirmCard(
                    prompt = state.pendingConfirm.prompt,
                    lang = lang,
                    onYes = { engine.confirmPending(true) },
                    onNo = { engine.confirmPending(false) },
                )
            }
            if (state.sessionActive && state.phase == Phase.THINKING && state.step > 0) {
                Text(
                    text = AgentLoopPolicy.progressLabel(state.step, lang),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Text(
                text = statusText(state, lang),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            MicButton(
                listening = state.phase == Phase.LISTENING,
                active = state.sessionActive,
                lang = lang,
                onClick = {
                    if (!state.sessionActive) onStartRequested() else engine.toggleMic()
                },
            )
            Spacer(Modifier.height(10.dp))
            if (state.sessionActive) {
                val remaining = ((state.sessionEndsAtMs - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
                val mm = OfflineCommandParser.toBengaliDigits((remaining / 60).toString().padStart(2, '0')).let { if (lang == "en") (remaining / 60).toString().padStart(2, '0') else it }
                val ss = OfflineCommandParser.toBengaliDigits((remaining % 60).toString().padStart(2, '0')).let { if (lang == "en") (remaining % 60).toString().padStart(2, '0') else it }
                Text(
                    text = tr(lang, "বাকি সময়: $mm:$ss", "Time left: $mm:$ss"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { engine.stopSession(engine.tr("ব্যবহারকারী সেশন বন্ধ করেছেন।", "Session stopped by the user.")) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        shape = RoundedCornerShape(50),
                    ) {
                        Icon(painterResource(R.drawable.ic_stop), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr(lang, "STOP — বন্ধ করুন", "STOP"))
                    }
                    OutlinedButton(onClick = { engine.extendSession(5) }, shape = RoundedCornerShape(50)) {
                        Text(tr(lang, "+৫ মিনিট", "+5 min"))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = tr(lang, "সেশন ${prefs.sessionMinutes} মিনিট পর নিজে থেকেই বন্ধ হবে।", "The session stops by itself after ${prefs.sessionMinutes} minutes."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                )
            } else {
                Text(
                    text = tr(lang, "ট্যাপ করুন এবং বাংলা বা ইংরেজিতে বলুন", "Tap and speak in Bengali or English"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

private fun statusText(state: AssistantUiState, lang: String): String = when {
    !state.sessionActive -> tr(lang, "ব্যবহার করতে মাইক বোতামে ট্যাপ করুন", "Tap the mic button to use Sokha")
    state.phase == Phase.LISTENING -> tr(lang, "শুনছি… কথা বলুন", "Listening… speak now")
    state.phase == Phase.THINKING -> tr(lang, "ভাবছি…", "Thinking…")
    state.phase == Phase.SPEAKING -> tr(lang, "বলছি…", "Speaking…")
    state.pendingConfirm != null -> tr(lang, "নিশ্চিতকরণের অপেক্ষায়", "Waiting for your confirmation")
    else -> tr(lang, "শুনছি… কথা বলুন", "Listening… speak now")
}

@Composable
private fun ConfirmCard(prompt: String, lang: String, onYes: () -> Unit, onNo: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(prompt, color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onYes, shape = RoundedCornerShape(50)) { Text(tr(lang, "হ্যাঁ, করুন", "Yes, do it")) }
                OutlinedButton(onClick = onNo, shape = RoundedCornerShape(50)) { Text(tr(lang, "না, বাতিল", "No, cancel")) }
            }
        }
    }
}

@Composable
private fun MessageBubble(m: ChatMessage) {
    when (m.role) {
        Role.SYSTEM -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = m.text,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
            )
        }
        Role.USER -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
                modifier = Modifier.widthIn(max = 300.dp),
            ) {
                Text(
                    text = m.text,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
                if (m.detail.isNotBlank()) {
                    Text(
                        text = m.detail,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp),
                    )
                }
            }
        }
        Role.SOKHA -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
                modifier = Modifier.widthIn(max = 320.dp),
            ) {
                Text(
                    text = m.text,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
                if (m.detail.isNotBlank()) {
                    Text(
                        text = m.detail,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MicButton(listening: Boolean, active: Boolean, lang: String, onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "micPulse")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(animation = tween(850), repeatMode = RepeatMode.Reverse),
        label = "micPulseScale",
    )
    val ringColor = MaterialTheme.colorScheme.primary
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(150.dp)) {
        if (listening) {
            Box(
                Modifier
                    .size(118.dp)
                    .graphicsLayer {
                        scaleX = pulse
                        scaleY = pulse
                        alpha = 0.35f
                    }
                    .clip(CircleShape)
                    .background(ringColor)
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(118.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        if (active) listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                        else listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
                    )
                )
                .clickable(onClick = onClick)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mic),
                contentDescription = tr(lang, if (active) "মাইক বন্ধ বা চালু করুন" else "সখা শুরু করুন", if (active) "Pause or resume the mic" else "Start Sokha"),
                tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(54.dp),
            )
        }
    }
}

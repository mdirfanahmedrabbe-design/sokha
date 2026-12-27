package com.irfan.sokha.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.Modifier
import com.irfan.sokha.assistant.SokhaEngine

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SokhaRoot(engine: SokhaEngine, onStartRequested: () -> Unit) {
    val prefs = engine.prefs
    val tick by prefs.changes.collectAsState()
    val state by engine.state.collectAsState()
    val lang = prefs.language
    val resumeTick = rememberResumeTick()

    var onboarding by remember { mutableStateOf(prefs.onboardingDone) }
    var screen by remember { mutableStateOf("chat") }

    LaunchedEffect(state.openScreen) {
        state.openScreen?.let { requested ->
            screen = requested
            engine.clearOpenScreen()
        }
    }

    if (!onboarding) {
        OnboardingScreen(
            engine = engine,
            lang = lang,
            resumeTick = resumeTick,
            onDone = {
                prefs.onboardingDone = true
                onboarding = true
            },
        )
        return
    }

    if (screen != "chat") {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(screenTitle(screen, lang)) },
                    navigationIcon = {
                        IconButton(onClick = { screen = "chat" }) {
                            Icon(Icons.Filled.ArrowBack, contentDescription = null)
                        }
                    },
                )
            },
            contentWindowInsets = WindowInsets.safeDrawing,
        ) { inner ->
            Box(Modifier.fillMaxSize().padding(inner)) {
                when (screen) {
                    "dashboard" -> DashboardScreen(engine = engine, lang = lang, onNavigate = { screen = it })
                    "memory" -> MemoryScreen(engine = engine, lang = lang)
                    "schedule" -> ScheduleScreen(engine = engine, lang = lang, resumeTick = resumeTick)
                    "task_log" -> TaskLogScreen(engine = engine, lang = lang)
                    "apps" -> AppsScreen(engine = engine, lang = lang, resumeTick = resumeTick)
                    "vault" -> VaultScreen(engine = engine, lang = lang)
                    "keys" -> KeysScreen(engine = engine, lang = lang)
                    "settings" -> SettingsScreen(engine = engine, lang = lang, resumeTick = resumeTick, onReplayOnboarding = {
                        prefs.onboardingDone = false
                        onboarding = false
                    })
                    "app_permissions" -> AppPermissionsScreen(engine = engine, lang = lang, resumeTick = resumeTick)
                    else -> HelpScreen(lang = lang)
                }
            }
        }
        return
    }

    ChatScreen(
        engine = engine,
        state = state,
        prefs = prefs,
        lang = lang,
        resumeTick = resumeTick,
        onStartRequested = onStartRequested,
        onOpenOnboarding = {
            prefs.onboardingDone = false
            onboarding = false
        },
        onNavigate = { screen = it },
    )
}

private fun screenTitle(screen: String, lang: String): String = when (screen) {
    "dashboard" -> if (lang == "en") "Dashboard" else "ড্যাশবোর্ড"
    "memory" -> if (lang == "en") "Memory" else "স্মৃতি"
    "instructions" -> if (lang == "en") "Rules" else "নির্দেশনা"
    "schedule" -> if (lang == "en") "Schedule" else "শিডিউল"
    "task_log" -> if (lang == "en") "Task log" else "টাস্ক লগ"
    "apps" -> if (lang == "en") "Apps" else "অ্যাপ"
    "vault" -> if (lang == "en") "Vault" else "ভল্ট"
    "keys" -> if (lang == "en") "Keys" else "কী"
    "settings" -> if (lang == "en") "Settings" else "সেটিংস"
    "app_permissions" -> if (lang == "en") "App permissions" else "অ্যাপ অনুমতি"
    else -> if (lang == "en") "Help" else "সাহায্য"
}

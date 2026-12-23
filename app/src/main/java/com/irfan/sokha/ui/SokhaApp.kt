package com.irfan.sokha.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.irfan.sokha.assistant.SokhaEngine

@Composable
fun SokhaRoot(engine: SokhaEngine, onStartRequested: () -> Unit) {
    val prefs = engine.prefs
    // Reading these makes the whole tree recompose when prefs or session state change.
    val tick by prefs.changes.collectAsState()
    val state by engine.state.collectAsState()
    val lang = prefs.language
    val resumeTick = rememberResumeTick()

    var onboarding by remember { mutableStateOf(prefs.onboardingDone) }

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

    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                    label = { Text(tr(lang, "হোম", "Home")) },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    label = { Text(tr(lang, "কী", "Keys")) },
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    label = { Text(tr(lang, "সেটিংস", "Settings")) },
                )
                NavigationBarItem(
                    selected = tab == 3,
                    onClick = { tab = 3 },
                    icon = { Icon(Icons.Filled.Info, contentDescription = null) },
                    label = { Text(tr(lang, "সাহায্য", "Help")) },
                )
            }
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            when (tab) {
                0 -> HomeScreen(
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
                )
                1 -> KeysScreen(engine = engine, lang = lang)
                2 -> SettingsScreen(
                    engine = engine,
                    lang = lang,
                    resumeTick = resumeTick,
                    onReplayOnboarding = {
                        prefs.onboardingDone = false
                        onboarding = false
                    },
                )
                else -> HelpScreen(lang = lang)
            }
        }
    }
}

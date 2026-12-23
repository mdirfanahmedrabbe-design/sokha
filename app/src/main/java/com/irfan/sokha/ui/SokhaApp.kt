package com.irfan.sokha.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.irfan.sokha.assistant.SokhaEngine

private data class TabItem(val icon: ImageVector, val bn: String, val en: String)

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

    val tabs = listOf(
        TabItem(Icons.Filled.Home, "হোম", "Home"),
        TabItem(Icons.Filled.Star, "মেমরি", "Memory"),
        TabItem(Icons.Filled.List, "নির্দেশনা", "Rules"),
        TabItem(Icons.Filled.DateRange, "সময়সূচি", "Schedule"),
        TabItem(Icons.Filled.Build, "অ্যাপ", "Apps"),
        TabItem(Icons.Filled.Lock, "কী", "Keys"),
        TabItem(Icons.Filled.Settings, "সেটিংস", "Settings"),
        TabItem(Icons.Filled.Info, "সাহায্য", "Help"),
    )

    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = {
                            Text(
                                text = tr(lang, item.bn, item.en),
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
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
                1 -> MemoryScreen(engine = engine, lang = lang)
                2 -> InstructionsScreen(engine = engine, lang = lang)
                3 -> ScheduleScreen(engine = engine, lang = lang, resumeTick = resumeTick)
                4 -> AppsScreen(engine = engine, lang = lang, resumeTick = resumeTick)
                5 -> KeysScreen(engine = engine, lang = lang)
                6 -> SettingsScreen(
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

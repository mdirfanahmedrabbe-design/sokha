package com.irfan.sokha.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SokhaColors = darkColorScheme(
    primary = Color(0xFF7DD3A8),
    onPrimary = Color(0xFF06281A),
    primaryContainer = Color(0xFF1C4A35),
    onPrimaryContainer = Color(0xFFC7F5DD),
    secondary = Color(0xFFFFC27D),
    onSecondary = Color(0xFF3A2200),
    secondaryContainer = Color(0xFF4A3618),
    onSecondaryContainer = Color(0xFFFFE2BD),
    background = Color(0xFF0D1117),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF11161D),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF1B232D),
    onSurfaceVariant = Color(0xFFB9C4CF),
    outline = Color(0xFF3A4552),
    error = Color(0xFFFF7B72),
    onError = Color(0xFF3B0905),
    errorContainer = Color(0xFF5A1712),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Composable
fun SokhaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SokhaColors, content = content)
}

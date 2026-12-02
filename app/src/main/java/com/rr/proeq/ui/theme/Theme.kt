package com.rr.proeq.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val StudioDarkColorScheme = darkColorScheme(
    primary = StudioCyan,
    onPrimary = StudioChassisDark,
    secondary = StudioAmber,
    onSecondary = StudioChassisDark,
    tertiary = StudioEmerald,
    background = StudioChassisDark,
    onBackground = TextPrimary,
    surface = StudioPanelDark,
    onSurface = TextPrimary,
    surfaceVariant = StudioCardDark,
    onSurfaceVariant = TextSecondary,
    outline = StudioBorderDark,
    error = StudioRed
)

@Composable
fun RrProEqTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        content = content
    )
}

package com.rr.proeq.ui.theme

import com.rr.proeq.ui.theme.LocalRrPalette

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

val LocalRrPalette = staticCompositionLocalOf {
    RrSkinPalette(
        mode = UiSkinMode.STUDIO_DARK,
        isLight = false,
        chassis = StudioChassisDark,
        panel = StudioPanelDark,
        card = StudioCardDark,
        border = StudioBorderDark,
        accentPrimary = StudioCyan,
        accentSecondary = StudioAmber,
        accentTertiary = StudioEmerald,
        textPrimary = TextPrimary,
        textSecondary = TextSecondary,
        textMuted = TextMuted,
        meterLow = StudioEmerald,
        meterMid = StudioAmber,
        meterHigh = StudioRed
    )
}

@Composable
fun RrProEqTheme(
    skinMode: UiSkinMode = SkinEngine.currentMode,
    content: @Composable () -> Unit
) {
    val palette = SkinEngine.rememberActivePalette(skinMode)
    CompositionLocalProvider(LocalRrPalette provides palette) {
        MaterialTheme(
            colorScheme = palette.toColorScheme(),
            content = content
        )
    }
}
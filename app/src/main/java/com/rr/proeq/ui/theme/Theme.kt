package com.rr.proeq.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.core.view.WindowCompat

val LocalRrPalette = staticCompositionLocalOf {
    SkinEngine.previewPalette(UiSkinMode.STUDIO_DARK, null)
}

val TabularNumStyle = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun rrTextFieldColors(palette: RrSkinPalette = LocalRrPalette.current): TextFieldColors {
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        focusedContainerColor = palette.recessed,
        unfocusedContainerColor = palette.recessed,
        focusedBorderColor = palette.accentPrimary,
        unfocusedBorderColor = palette.border,
        focusedLabelColor = palette.accentPrimary,
        unfocusedLabelColor = palette.textSecondary,
        focusedPlaceholderColor = palette.textMuted,
        unfocusedPlaceholderColor = palette.textMuted,
        cursorColor = palette.accentPrimary,
        focusedLeadingIconColor = palette.accentPrimary,
        unfocusedLeadingIconColor = palette.textSecondary,
        focusedTrailingIconColor = palette.textSecondary,
        unfocusedTrailingIconColor = palette.textMuted
    )
}

@Composable
fun RrProEqTheme(
    skinMode: UiSkinMode = SkinEngine.currentMode,
    content: @Composable () -> Unit
) {
    val palette = SkinEngine.rememberActivePalette(skinMode)
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = palette.panel.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = palette.panel.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = palette.isLight
            controller.isAppearanceLightNavigationBars = palette.isLight
        }
    }

    CompositionLocalProvider(LocalRrPalette provides palette) {
        MaterialTheme(
            colorScheme = palette.toColorScheme(),
            content = content
        )
    }
}

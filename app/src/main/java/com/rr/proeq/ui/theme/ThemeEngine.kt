package com.rr.proeq.ui.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class UiSkinMode(val label: String, val subtitle: String) {
    STUDIO_DARK("Studio Dark", "Rack studio gelap kontras tinggi (default)"),
    MINIMALIST_LIGHT("Minimalist Light", "Permukaan terang bersih & mudah dibaca"),
    RETRO_VU_ANALOG("Retro VU Analog", "Nuansa konsol analog hangat & aksen VU"),
    DYNAMIC_ACCENT("Dynamic Accent", "Aksen warna dinamis yang dapat disesuaikan")
}

@Immutable
data class RrSkinPalette(
    val mode: UiSkinMode,
    val isLight: Boolean,
    val chassis: Color,
    val panel: Color,
    val card: Color,
    val border: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentTertiary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val meterLow: Color,
    val meterMid: Color,
    val meterHigh: Color
) {
    fun toColorScheme(): ColorScheme {
        return if (isLight) {
            lightColorScheme(
                primary = accentPrimary,
                onPrimary = Color.White,
                secondary = accentSecondary,
                onSecondary = Color.White,
                tertiary = accentTertiary,
                background = chassis,
                onBackground = textPrimary,
                surface = panel,
                onSurface = textPrimary,
                surfaceVariant = card,
                onSurfaceVariant = textSecondary,
                outline = border,
                error = meterHigh
            )
        } else {
            darkColorScheme(
                primary = accentPrimary,
                onPrimary = chassis,
                secondary = accentSecondary,
                onSecondary = chassis,
                tertiary = accentTertiary,
                background = chassis,
                onBackground = textPrimary,
                surface = panel,
                onSurface = textPrimary,
                surfaceVariant = card,
                onSurfaceVariant = textSecondary,
                outline = border,
                error = meterHigh
            )
        }
    }
}

object SkinEngine {
    private const val PREFS_NAME = "rr_proeq_skin_prefs"
    private const val KEY_SKIN_MODE = "skin_mode"
    private const val KEY_DYNAMIC_HEX = "dynamic_accent_hex"

    var currentMode by mutableStateOf(UiSkinMode.STUDIO_DARK)
        private set

    var customAccentHex by mutableStateOf<Long?>(null)
        private set

    fun initialize(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedName = prefs.getString(KEY_SKIN_MODE, UiSkinMode.STUDIO_DARK.name)
            currentMode = UiSkinMode.values().firstOrNull { it.name == savedName } ?: UiSkinMode.STUDIO_DARK
            if (prefs.contains(KEY_DYNAMIC_HEX)) {
                customAccentHex = prefs.getLong(KEY_DYNAMIC_HEX, 0L).takeIf { it != 0L }
            }
        } catch (_: Exception) {
        }
    }

    fun selectSkin(context: Context, mode: UiSkinMode) {
        currentMode = mode
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString(KEY_SKIN_MODE, mode.name).apply()
        } catch (_: Exception) {
        }
    }

    fun updateDynamicAccentColor(context: Context, argbColor: Int?) {
        val longColor = argbColor?.toLong()?.and(0xFFFFFFFFL)
        customAccentHex = longColor
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (longColor != null) {
                prefs.edit().putLong(KEY_DYNAMIC_HEX, longColor).apply()
            } else {
                prefs.edit().remove(KEY_DYNAMIC_HEX).apply()
            }
        } catch (_: Exception) {
        }
    }

    @Composable
    fun rememberActivePalette(mode: UiSkinMode = currentMode): RrSkinPalette {
        val context = LocalContext.current
        LaunchedEffect(context) {
            initialize(context)
        }
        val activeDynamicAccent: Color = customAccentHex?.let { Color(it) } ?: StudioPurple

        return when (mode) {
            UiSkinMode.STUDIO_DARK -> RrSkinPalette(
                mode = mode,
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
            UiSkinMode.MINIMALIST_LIGHT -> RrSkinPalette(
                mode = mode,
                isLight = true,
                chassis = Color(0xFFF4F6F9),
                panel = Color(0xFFFFFFFF),
                card = Color(0xFFE9EEF5),
                border = Color(0xFFCBD5E1),
                accentPrimary = Color(0xFF0284C7),
                accentSecondary = Color(0xFFD97706),
                accentTertiary = Color(0xFF059669),
                textPrimary = Color(0xFF0F172A),
                textSecondary = Color(0xFF475569),
                textMuted = Color(0xFF64748B),
                meterLow = Color(0xFF059669),
                meterMid = Color(0xFFD97706),
                meterHigh = Color(0xFFDC2626)
            )
            UiSkinMode.RETRO_VU_ANALOG -> RrSkinPalette(
                mode = mode,
                isLight = false,
                chassis = Color(0xFF17120E),
                panel = Color(0xFF231B14),
                card = Color(0xFF2F241B),
                border = Color(0xFF4A3828),
                accentPrimary = Color(0xFFFFB020),
                accentSecondary = Color(0xFFE05A2B),
                accentTertiary = Color(0xFFE6C667),
                textPrimary = Color(0xFFFDF6E7),
                textSecondary = Color(0xFFD6C2A5),
                textMuted = Color(0xFF9C866A),
                meterLow = Color(0xFFE6C667),
                meterMid = Color(0xFFFF8C24),
                meterHigh = Color(0xFFFF3B30)
            )
            UiSkinMode.DYNAMIC_ACCENT -> RrSkinPalette(
                mode = mode,
                isLight = false,
                chassis = StudioChassisDark,
                panel = StudioPanelDark,
                card = StudioCardDark,
                border = StudioBorderDark,
                accentPrimary = activeDynamicAccent,
                accentSecondary = StudioAmber,
                accentTertiary = StudioEmerald,
                textPrimary = TextPrimary,
                textSecondary = TextSecondary,
                textMuted = TextMuted,
                meterLow = StudioEmerald,
                meterMid = activeDynamicAccent,
                meterHigh = StudioRed
            )
        }
    }
}
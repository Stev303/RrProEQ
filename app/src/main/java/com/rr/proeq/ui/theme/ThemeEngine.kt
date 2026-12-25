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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext

enum class UiSkinMode(val label: String, val subtitle: String) {
    STUDIO_DARK("Studio Dark", "Konsol rack studio gelap kontras tinggi"),
    MINIMALIST_LIGHT("Minimalist Light", "Permukaan terang bersih & tajam di luar ruang"),
    RETRO_VU_ANALOG("Retro VU Analog", "Nuansa konsol tabung hangat & meter amber"),
    DYNAMIC_ACCENT("Dynamic Accent", "Rack gelap dengan aksen ungu/kustom modern")
}

@Immutable
data class RrSkinPalette(
    val mode: UiSkinMode,
    val isLight: Boolean,
    val chassis: Color,
    val panel: Color,
    val card: Color,
    val recessed: Color,
    val border: Color,
    val borderSubtle: Color,
    val gridLine: Color,
    val zeroLine: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentTertiary: Color,
    val accentSpatial: Color,
    val danger: Color,
    val onAccent: Color,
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
                onPrimary = onAccent,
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
                outlineVariant = borderSubtle,
                error = danger
            )
        } else {
            darkColorScheme(
                primary = accentPrimary,
                onPrimary = onAccent,
                secondary = accentSecondary,
                onSecondary = onAccent,
                tertiary = accentTertiary,
                background = chassis,
                onBackground = textPrimary,
                surface = panel,
                onSurface = textPrimary,
                surfaceVariant = card,
                onSurfaceVariant = textSecondary,
                outline = border,
                outlineVariant = borderSubtle,
                error = danger
            )
        }
    }
}

private fun contrastOnColor(accent: Color): Color {
    return if (accent.luminance() > 0.42f) Color(0xFF0A0D12) else Color.White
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

    fun previewPalette(mode: UiSkinMode, customHex: Long? = customAccentHex): RrSkinPalette {
        val activeDynamicAccent: Color = customHex?.let { Color(it) } ?: StudioPurple

        return when (mode) {
            UiSkinMode.STUDIO_DARK -> RrSkinPalette(
                mode = mode,
                isLight = false,
                chassis = StudioChassisDark,
                panel = StudioPanelDark,
                card = StudioCardDark,
                recessed = StudioRecessedDark,
                border = StudioBorderDark,
                borderSubtle = StudioBorderSubtleDark,
                gridLine = Color(0xFF18202B),
                zeroLine = Color(0xFF334155),
                accentPrimary = StudioCyan,
                accentSecondary = StudioAmber,
                accentTertiary = StudioEmerald,
                accentSpatial = StudioPurple,
                danger = StudioRed,
                onAccent = Color(0xFF071018),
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
                chassis = Color(0xFFF1F5F9),
                panel = Color(0xFFFFFFFF),
                card = Color(0xFFE6EDF5),
                recessed = Color(0xFFEFF4F9),
                border = Color(0xFFCBD5E1),
                borderSubtle = Color(0xFFE2E8F0),
                gridLine = Color(0xFFD5DFEA),
                zeroLine = Color(0xFF94A3B8),
                accentPrimary = Color(0xFF0369A1),
                accentSecondary = Color(0xFFC2410C),
                accentTertiary = Color(0xFF047857),
                accentSpatial = Color(0xFF7C3AED),
                danger = Color(0xFFDC2626),
                onAccent = Color.White,
                textPrimary = Color(0xFF0F172A),
                textSecondary = Color(0xFF334155),
                textMuted = Color(0xFF64748B),
                meterLow = Color(0xFF059669),
                meterMid = Color(0xFFD97706),
                meterHigh = Color(0xFFDC2626)
            )
            UiSkinMode.RETRO_VU_ANALOG -> RrSkinPalette(
                mode = mode,
                isLight = false,
                chassis = Color(0xFF140F0B),
                panel = Color(0xFF201812),
                card = Color(0xFF2C2118),
                recessed = Color(0xFF100B08),
                border = Color(0xFF4A3727),
                borderSubtle = Color(0xFF36281D),
                gridLine = Color(0xFF2A1F16),
                zeroLine = Color(0xFF6A4E37),
                accentPrimary = Color(0xFFFFB732),
                accentSecondary = Color(0xFFEA6B35),
                accentTertiary = Color(0xFFE8C868),
                accentSpatial = Color(0xFFD98A4E),
                danger = Color(0xFFFF5247),
                onAccent = Color(0xFF18100A),
                textPrimary = Color(0xFFFDF5E6),
                textSecondary = Color(0xFFD8C2A4),
                textMuted = Color(0xFFA0896C),
                meterLow = Color(0xFFE8C868),
                meterMid = Color(0xFFFF9029),
                meterHigh = Color(0xFFFF453A)
            )
            UiSkinMode.DYNAMIC_ACCENT -> RrSkinPalette(
                mode = mode,
                isLight = false,
                chassis = StudioChassisDark,
                panel = StudioPanelDark,
                card = StudioCardDark,
                recessed = StudioRecessedDark,
                border = StudioBorderDark,
                borderSubtle = StudioBorderSubtleDark,
                gridLine = Color(0xFF191E2A),
                zeroLine = Color(0xFF364154),
                accentPrimary = activeDynamicAccent,
                accentSecondary = StudioAmber,
                accentTertiary = StudioEmerald,
                accentSpatial = StudioCyan,
                danger = StudioRed,
                onAccent = contrastOnColor(activeDynamicAccent),
                textPrimary = TextPrimary,
                textSecondary = TextSecondary,
                textMuted = TextMuted,
                meterLow = StudioEmerald,
                meterMid = activeDynamicAccent,
                meterHigh = StudioRed
            )
        }
    }

    @Composable
    fun rememberActivePalette(mode: UiSkinMode = currentMode): RrSkinPalette {
        val context = LocalContext.current
        LaunchedEffect(context) {
            initialize(context)
        }
        return previewPalette(mode, customAccentHex)
    }
}

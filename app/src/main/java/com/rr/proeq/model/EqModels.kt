package com.rr.proeq.model

import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow

enum class FilterType(val label: String, val shortLabel: String) {
    BELL("Bell (Peak)", "BELL"),
    LOW_SHELF("Low Shelf", "L-SHF"),
    HIGH_SHELF("High Shelf", "H-SHF"),
    LOW_CUT("Low Cut (HPF)", "L-CUT"),
    HIGH_CUT("High Cut (LPF)", "H-CUT")
}

data class EqBandState(
    val index: Int,
    val frequency: Float,
    val gainDb: Float = 0f,
    val qFactor: Float = 1.41f,
    val filterType: FilterType = FilterType.BELL,
    val enabled: Boolean = true
)

data class CompressorState(
    val enabled: Boolean = true,
    val thresholdDb: Float = -18f,
    val ratio: Float = 3.0f,
    val attackMs: Float = 15f,
    val releaseMs: Float = 120f,
    val kneeDb: Float = 6f,
    val makeupGainDb: Float = 0f,
    val autoMakeup: Boolean = false
)

data class MasterKnobsState(
    val clarity: Float = 0f,
    val virtualizer: Float = 0f,
    val limiterCeilingDb: Float = -0.3f,
    val limiterDriveDb: Float = 0f,
    val surround: Float = 0f
)

enum class RotationDirection(val label: String, val shortLabel: String) {
    CLOCKWISE("Clockwise", "CW"),
    COUNTER_CLOCKWISE("Counter-Clockwise", "CCW"),
    PING_PONG("Ping-Pong (L ↔ R)", "PING-PONG")
}

data class Rotation360State(
    val enabled: Boolean = false,
    val speedHz: Float = 0.25f,
    val direction: RotationDirection = RotationDirection.CLOCKWISE,
    val depthPercent: Float = 75f,
    val surroundWidthPercent: Float = 65f
)

enum class PresetCategory(val displayName: String) {
    FACTORY("Bawaan Studio"),
    USER("Preset Saya"),
    GEMINI_AI("Gemini AI")
}

data class RrProEqPreset(
    val id: Long = 0L,
    val name: String,
    val category: PresetCategory = PresetCategory.USER,
    val bands: List<EqBandState> = Iso31Bands.createDefaultBands(),
    val compressor: CompressorState = CompressorState(),
    val knobs: MasterKnobsState = MasterKnobsState(),
    val rotation360: Rotation360State = Rotation360State(),
    val createdAt: Long = System.currentTimeMillis(),
    val proModulesJson: String? = null
)

object Iso31Bands {
    val FREQUENCIES = floatArrayOf(
        20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f,
        200f, 250f, 315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f,
        2000f, 2500f, 3150f, 4000f, 5000f, 6300f, 8000f, 10000f, 12500f, 16000f, 20000f
    )

    fun formatFreq(freq: Float): String = when {
        freq >= 1000f -> {
            val k = freq / 1000f
            if (k % 1f == 0f) "${k.toInt()}k" else String.format(Locale.US, "%.1fk", k)
        }
        freq % 1f == 0f -> "${freq.toInt()}"
        else -> String.format(Locale.US, "%.1f", freq)
    }

    fun createDefaultBands(): List<EqBandState> = FREQUENCIES.mapIndexed { index, freq ->
        val defaultType = when (index) {
            0 -> FilterType.LOW_SHELF
            30 -> FilterType.HIGH_SHELF
            else -> FilterType.BELL
        }
        EqBandState(
            index = index,
            frequency = freq,
            gainDb = 0f,
            qFactor = 1.41f,
            filterType = defaultType,
            enabled = true
        )
    }

    fun computeFilterContribution(fTarget: Float, band: EqBandState): Float {
        if (!band.enabled) return 0f
        val f0 = band.frequency.coerceAtLeast(10f)
        val safeTarget = fTarget.coerceAtLeast(10f)
        val signedOctaves = (ln((safeTarget / f0).toDouble()) / ln(2.0)).toFloat()
        val octaves = abs(signedOctaves)
        val bandwidth = 1.0f / band.qFactor.coerceIn(0.1f, 10f)

        return when (band.filterType) {
            FilterType.BELL -> {
                if (band.gainDb == 0f) 0f
                else {
                    val exponent = -0.5f * (octaves / (bandwidth * 0.55f)).pow(2)
                    band.gainDb * exp(exponent)
                }
            }
            FilterType.LOW_SHELF -> {
                if (band.gainDb == 0f) 0f
                else {
                    val slope = band.qFactor.coerceIn(0.3f, 4f) * 2.5f
                    val transition = 1f / (1f + exp(signedOctaves * slope))
                    band.gainDb * transition
                }
            }
            FilterType.HIGH_SHELF -> {
                if (band.gainDb == 0f) 0f
                else {
                    val slope = band.qFactor.coerceIn(0.3f, 4f) * 2.5f
                    val transition = 1f / (1f + exp(-signedOctaves * slope))
                    band.gainDb * transition
                }
            }
            FilterType.LOW_CUT -> {
                if (safeTarget < f0) (-18f * octaves * band.qFactor.coerceIn(0.5f, 2f)).coerceAtLeast(-24f)
                else 0f
            }
            FilterType.HIGH_CUT -> {
                if (safeTarget > f0) (-18f * octaves * band.qFactor.coerceIn(0.5f, 2f)).coerceAtLeast(-24f)
                else 0f
            }
        }
    }

    fun computeCompositeGain(fTarget: Float, bands: List<EqBandState>): Float {
        var total = 0f
        for (band in bands) {
            total += computeFilterContribution(fTarget, band)
        }
        return total.coerceIn(-24f, 24f)
    }
}
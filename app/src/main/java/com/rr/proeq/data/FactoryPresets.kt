package com.rr.proeq.data

import com.rr.proeq.model.CompressorState
import com.rr.proeq.model.FilterType
import com.rr.proeq.model.Iso31Bands
import com.rr.proeq.model.MasterKnobsState
import com.rr.proeq.model.PresetCategory
import com.rr.proeq.model.Rotation360State
import com.rr.proeq.model.RotationDirection
import com.rr.proeq.model.RrProEqPreset

object FactoryPresets {

    fun getAll(): List<RrProEqPreset> = listOf(
        RrProEqPreset(
            id = -1L,
            name = "Flat Studio (Reference)",
            category = PresetCategory.FACTORY,
            bands = Iso31Bands.createDefaultBands(),
            compressor = CompressorState(enabled = false),
            knobs = MasterKnobsState(clarity = 0f, virtualizer = 0f, limiterCeilingDb = -0.3f, limiterDriveDb = 0f, surround = 0f),
            rotation360 = Rotation360State(enabled = false, speedHz = 0.25f, direction = RotationDirection.CLOCKWISE, depthPercent = 75f, surroundWidthPercent = 65f)
        ),
        RrProEqPreset(
            id = -2L,
            name = "Vocal Presence & Air",
            category = PresetCategory.FACTORY,
            bands = buildCustomCurve(
                mapOf(
                    0 to -4.0f, 1 to -3.0f, 2 to -2.0f, 3 to -1.0f,
                    11 to -2.5f, 12 to -2.0f,
                    21 to 2.5f, 22 to 3.5f, 23 to 3.0f,
                    27 to 2.5f, 28 to 3.5f, 29 to 4.0f
                ),
                lowCutIndex = 2
            ),
            compressor = CompressorState(
                enabled = true,
                thresholdDb = -20f,
                ratio = 3.2f,
                attackMs = 12f,
                releaseMs = 110f,
                kneeDb = 8f,
                makeupGainDb = 2.0f,
                autoMakeup = false
            ),
            knobs = MasterKnobsState(clarity = 48f, virtualizer = 20f, limiterCeilingDb = -0.5f, limiterDriveDb = 1.5f, surround = 15f),
            rotation360 = Rotation360State(enabled = false, speedHz = 0.20f, direction = RotationDirection.CLOCKWISE, depthPercent = 60f, surroundWidthPercent = 55f)
        ),
        RrProEqPreset(
            id = -3L,
            name = "Deep Punchy Bass",
            category = PresetCategory.FACTORY,
            bands = buildCustomCurve(
                mapOf(
                    1 to 4.5f, 2 to 6.0f, 3 to 5.5f, 4 to 4.0f, 5 to 2.5f,
                    11 to -2.0f, 12 to -2.5f, 13 to -1.5f,
                    22 to 1.5f, 25 to 2.5f, 28 to 3.0f
                )
            ),
            compressor = CompressorState(
                enabled = true,
                thresholdDb = -16f,
                ratio = 4.0f,
                attackMs = 22f,
                releaseMs = 140f,
                kneeDb = 6f,
                makeupGainDb = 2.5f
            ),
            knobs = MasterKnobsState(clarity = 30f, virtualizer = 25f, limiterCeilingDb = -0.3f, limiterDriveDb = 2.0f, surround = 10f),
            rotation360 = Rotation360State(enabled = false, speedHz = 0.25f, direction = RotationDirection.CLOCKWISE, depthPercent = 70f, surroundWidthPercent = 60f)
        ),
        RrProEqPreset(
            id = -4L,
            name = "Acoustic & Pop Warmth",
            category = PresetCategory.FACTORY,
            bands = buildCustomCurve(
                mapOf(
                    3 to 2.0f, 4 to 2.5f, 6 to 1.5f,
                    14 to -1.5f, 15 to -1.5f,
                    20 to 1.5f, 23 to 2.0f, 26 to 2.5f, 28 to 3.0f
                )
            ),
            compressor = CompressorState(
                enabled = true,
                thresholdDb = -21f,
                ratio = 2.5f,
                attackMs = 18f,
                releaseMs = 160f,
                kneeDb = 10f,
                makeupGainDb = 1.5f
            ),
            knobs = MasterKnobsState(clarity = 35f, virtualizer = 35f, limiterCeilingDb = -0.5f, limiterDriveDb = 1.0f, surround = 25f),
            rotation360 = Rotation360State(enabled = false, speedHz = 0.18f, direction = RotationDirection.PING_PONG, depthPercent = 65f, surroundWidthPercent = 70f)
        ),
        RrProEqPreset(
            id = -5L,
            name = "360° Live Concert Orbit",
            category = PresetCategory.FACTORY,
            bands = buildCustomCurve(
                mapOf(
                    2 to 3.5f, 3 to 4.0f, 4 to 2.5f,
                    12 to -2.0f, 16 to -1.5f,
                    22 to 2.5f, 24 to 3.5f, 27 to 4.0f, 29 to 3.5f
                )
            ),
            compressor = CompressorState(
                enabled = true,
                thresholdDb = -17f,
                ratio = 3.5f,
                attackMs = 10f,
                releaseMs = 130f,
                kneeDb = 6f,
                makeupGainDb = 2.5f
            ),
            knobs = MasterKnobsState(clarity = 45f, virtualizer = 65f, limiterCeilingDb = -0.4f, limiterDriveDb = 2.5f, surround = 55f),
            rotation360 = Rotation360State(
                enabled = true,
                speedHz = 0.22f,
                direction = RotationDirection.CLOCKWISE,
                depthPercent = 82f,
                surroundWidthPercent = 85f
            )
        ),
        RrProEqPreset(
            id = -6L,
            name = "Gaming Footsteps & Detail",
            category = PresetCategory.FACTORY,
            bands = buildCustomCurve(
                mapOf(
                    0 to -6.0f, 1 to -5.0f, 2 to -4.0f, 3 to -2.5f,
                    19 to 3.0f, 20 to 4.5f, 21 to 5.5f, 22 to 5.0f, 23 to 4.0f, 25 to 3.0f
                ),
                lowCutIndex = 2
            ),
            compressor = CompressorState(
                enabled = true,
                thresholdDb = -26f,
                ratio = 5.0f,
                attackMs = 4f,
                releaseMs = 80f,
                kneeDb = 4f,
                makeupGainDb = 4.5f
            ),
            knobs = MasterKnobsState(clarity = 75f, virtualizer = 70f, limiterCeilingDb = -0.2f, limiterDriveDb = 3.0f, surround = 45f),
            rotation360 = Rotation360State(enabled = false, speedHz = 0.25f, direction = RotationDirection.CLOCKWISE, depthPercent = 75f, surroundWidthPercent = 75f)
        )
    )

    private fun buildCustomCurve(
        gains: Map<Int, Float>,
        lowCutIndex: Int? = null
    ) = Iso31Bands.createDefaultBands().map { band ->
        val g = gains[band.index] ?: 0f
        val type = if (lowCutIndex != null && band.index == lowCutIndex) {
            FilterType.LOW_CUT
        } else {
            band.filterType
        }
        band.copy(gainDb = g, filterType = type)
    }
}

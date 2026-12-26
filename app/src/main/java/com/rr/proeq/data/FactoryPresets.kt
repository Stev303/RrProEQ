package com.rr.proeq.data

import com.rr.proeq.model.CompressorState
import com.rr.proeq.model.EqBandState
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
            id = -5L,
            name = "Rr Setting global",
            category = PresetCategory.FACTORY,
            bands = listOf(
                EqBandState(index = 0, frequency = 20f, gainDb = -2.5f, qFactor = 0.8f, filterType = FilterType.LOW_CUT, enabled = true),
                EqBandState(index = 1, frequency = 25f, gainDb = -1.0f, qFactor = 1.2f, filterType = FilterType.LOW_SHELF, enabled = true),
                EqBandState(index = 2, frequency = 31.5f, gainDb = 1.5f, qFactor = 1.41f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 3, frequency = 40f, gainDb = 2.5f, qFactor = 1.41f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 4, frequency = 50f, gainDb = 3.0f, qFactor = 1.3f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 5, frequency = 63f, gainDb = 2.2f, qFactor = 1.41f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 6, frequency = 80f, gainDb = 1.0f, qFactor = 1.6f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 7, frequency = 100f, gainDb = -0.8f, qFactor = 1.8f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 8, frequency = 125f, gainDb = -1.5f, qFactor = 1.8f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 9, frequency = 160f, gainDb = -1.8f, qFactor = 1.7f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 10, frequency = 200f, gainDb = -1.2f, qFactor = 1.6f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 11, frequency = 250f, gainDb = -1.6f, qFactor = 1.9f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 12, frequency = 315f, gainDb = -1.0f, qFactor = 1.8f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 13, frequency = 400f, gainDb = -1.4f, qFactor = 1.8f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 14, frequency = 500f, gainDb = -0.8f, qFactor = 1.6f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 15, frequency = 630f, gainDb = 0.5f, qFactor = 1.5f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 16, frequency = 800f, gainDb = 1.2f, qFactor = 1.5f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 17, frequency = 1000f, gainDb = 1.5f, qFactor = 1.41f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 18, frequency = 1250f, gainDb = 1.8f, qFactor = 1.41f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 19, frequency = 1600f, gainDb = 2.2f, qFactor = 1.41f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 20, frequency = 2000f, gainDb = 2.6f, qFactor = 1.3f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 21, frequency = 2500f, gainDb = 2.4f, qFactor = 1.41f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 22, frequency = 3150f, gainDb = 1.6f, qFactor = 1.6f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 23, frequency = 4000f, gainDb = 0.8f, qFactor = 1.8f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 24, frequency = 5000f, gainDb = 1.4f, qFactor = 1.6f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 25, frequency = 6300f, gainDb = 1.8f, qFactor = 1.5f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 26, frequency = 8000f, gainDb = 2.5f, qFactor = 1.41f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 27, frequency = 10000f, gainDb = 3.2f, qFactor = 1.2f, filterType = FilterType.BELL, enabled = true),
                EqBandState(index = 28, frequency = 12500f, gainDb = 3.8f, qFactor = 1.1f, filterType = FilterType.HIGH_SHELF, enabled = true),
                EqBandState(index = 29, frequency = 16000f, gainDb = 4.2f, qFactor = 1.0f, filterType = FilterType.HIGH_SHELF, enabled = true),
                EqBandState(index = 30, frequency = 20000f, gainDb = 3.5f, qFactor = 0.9f, filterType = FilterType.HIGH_SHELF, enabled = true)
            ),
            compressor = CompressorState(
                enabled = true,
                thresholdDb = -16.5f,
                ratio = 3.2f,
                attackMs = 12.0f,
                releaseMs = 110.0f,
                kneeDb = 6.0f,
                makeupGainDb = 2.5f,
                autoMakeup = false
            ),
            knobs = MasterKnobsState(
                clarity = 52f,
                virtualizer = 35f,
                limiterCeilingDb = -0.3f,
                limiterDriveDb = 1.5f,
                surround = 28f
            ),
            rotation360 = Rotation360State(
                enabled = false,
                speedHz = 0.25f,
                direction = RotationDirection.CLOCKWISE,
                depthPercent = 75f,
                surroundWidthPercent = 65f
            )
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
    ) + karaokePresets()

    private fun karaokePresets(): List<RrProEqPreset> = listOf(
        karaoke("Dangdut Koplo", mapOf(3 to 2.0f, 4 to 3.0f, 5 to 4.0f, 6 to 2.5f, 12 to -1.5f, 20 to 2.0f, 22 to 3.0f, 25 to 1.5f), -19f, 3.2f),
        karaoke("Dangdut Original", mapOf(4 to 1.5f, 8 to -1.0f, 17 to 1.5f, 19 to 2.5f, 21 to 2.0f, 25 to 1.0f), -20f, 2.8f),
        karaoke("Pop Indonesia", mapOf(4 to 1.5f, 11 to -1.0f, 18 to 1.5f, 20 to 2.0f, 23 to 1.5f, 28 to 1.5f), -21f, 2.6f),
        karaoke("Rock", mapOf(3 to 2.0f, 5 to 2.0f, 12 to -2.0f, 18 to 1.5f, 21 to 2.5f, 24 to 2.0f), -18f, 3.5f),
        karaoke("Slow Rock", mapOf(3 to 1.5f, 7 to 1.0f, 13 to -1.0f, 18 to 1.0f, 21 to 2.0f, 27 to 1.5f), -21f, 2.8f),
        karaoke("Reggae", mapOf(3 to 2.0f, 5 to 2.5f, 11 to -1.5f, 18 to 1.0f, 21 to 1.5f, 25 to 1.5f), -19f, 3.0f),
        karaoke("Campursari", mapOf(4 to 1.5f, 9 to -1.0f, 17 to 1.5f, 20 to 2.0f, 23 to 1.0f, 27 to 1.0f), -21f, 2.7f),
        karaoke("Akustik", mapOf(4 to 1.0f, 12 to -1.0f, 17 to 1.5f, 20 to 1.5f, 24 to 1.0f, 28 to 1.0f), -23f, 2.2f),
        karaoke("DJ Remix", mapOf(3 to 3.0f, 5 to 3.5f, 12 to -2.0f, 20 to 2.0f, 24 to 2.5f, 28 to 2.0f), -17f, 4.0f),
        karaoke("House Music", mapOf(3 to 3.0f, 5 to 3.0f, 12 to -1.5f, 19 to 1.5f, 23 to 2.0f, 27 to 1.5f), -18f, 3.6f),
        karaoke("Karaoke Profesional", mapOf(2 to -1.0f, 10 to -1.0f, 17 to 1.5f, 20 to 2.0f, 24 to 1.0f, 28 to 1.0f), -22f, 2.5f),
        karaoke("Live Streaming BIGO / TikTok", mapOf(2 to -1.5f, 8 to -1.0f, 18 to 1.5f, 20 to 2.0f, 23 to 1.5f, 26 to -1.0f), -24f, 2.4f)
    )

    private fun karaoke(name: String, gains: Map<Int, Float>, thresholdDb: Float, ratio: Float) = RrProEqPreset(
        id = -1000L - (name.hashCode().toLong() and 0x7fffffffL),
        name = name,
        category = PresetCategory.FACTORY,
        bands = buildCustomCurve(gains),
        compressor = CompressorState(
            enabled = true,
            thresholdDb = thresholdDb,
            ratio = ratio,
            attackMs = 14f,
            releaseMs = 125f,
            kneeDb = 7f,
            makeupGainDb = 1.5f
        ),
        knobs = MasterKnobsState(clarity = 30f, virtualizer = 12f, limiterCeilingDb = -0.5f, limiterDriveDb = 1f, surround = 10f),
        rotation360 = Rotation360State(enabled = false, speedHz = 0.2f, direction = RotationDirection.CLOCKWISE, depthPercent = 60f, surroundWidthPercent = 60f)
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
package com.rr.proeq.audio

import android.media.audiofx.DynamicsProcessing
import android.util.Log
import com.rr.proeq.model.CompressorState
import com.rr.proeq.model.EqBandState
import com.rr.proeq.model.Iso31Bands
import com.rr.proeq.model.MasterKnobsState

class DynamicsController {

    companion object {
        private const val TAG = "RrDynamicsController"
        private const val PRIORITY = Int.MAX_VALUE
        private const val CHANNEL_COUNT = 2
        private const val PRE_EQ_BANDS = 31
        private const val MBC_BANDS = 1
        private const val POST_EQ_BANDS = 6 // 0..3 = Clarity, 4..5 = 360° Front-to-Rear Pinna Cue
    }

    private var dynamicsProcessing: DynamicsProcessing? = null
    private var isEngineEnabled: Boolean = true

    private var cachedBands: List<EqBandState> = Iso31Bands.createDefaultBands()
    private var cachedCompressor: CompressorState = CompressorState()
    private var cachedKnobs: MasterKnobsState = MasterKnobsState()

    fun attachToSession(audioSessionId: Int): Boolean {
        release()
        return try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                CHANNEL_COUNT,
                true, PRE_EQ_BANDS,
                true, MBC_BANDS,
                true, POST_EQ_BANDS,
                true
            ).build()

            dynamicsProcessing = DynamicsProcessing(PRIORITY, audioSessionId, config).apply {
                enabled = isEngineEnabled
            }

            applyAllBands(cachedBands)
            applyCompressor(cachedCompressor)
            applyClarity(cachedKnobs.clarity)
            applyLimiter(cachedKnobs.limiterCeilingDb, cachedKnobs.limiterDriveDb)
            resetSpatial360Cues()

            Log.i(TAG, "DynamicsProcessing aktif pada sessionId=$audioSessionId")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Gagal inisialisasi DynamicsProcessing: ${e.message}", e)
            false
        }
    }

    fun setEngineEnabled(enabled: Boolean) {
        isEngineEnabled = enabled
        try {
            dynamicsProcessing?.enabled = enabled
            if (!enabled) {
                resetSpatial360Cues()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error toggle bypass: ${e.message}")
        }
    }

    fun applyAllBands(bands: List<EqBandState>) {
        cachedBands = bands
        val dp = dynamicsProcessing ?: return

        try {
            val targetFreqs = Iso31Bands.FREQUENCIES
            for (i in targetFreqs.indices) {
                val fTarget = targetFreqs[i]
                val compositeGain = Iso31Bands.computeCompositeGain(fTarget, bands)
                val hwBand = DynamicsProcessing.EqBand(true, fTarget, compositeGain)
                dp.setPreEqBandAllChannelsTo(i, hwBand)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error applyAllBands: ${e.message}")
        }
    }

    fun applyCompressor(comp: CompressorState) {
        cachedCompressor = comp
        val dp = dynamicsProcessing ?: return

        try {
            val autoGain = if (comp.autoMakeup && comp.enabled) {
                ((-comp.thresholdDb) * (1f - (1f / comp.ratio.coerceAtLeast(1f))) * 0.45f)
                    .coerceIn(0f, 18f)
            } else 0f

            val totalMakeup = (comp.makeupGainDb + autoGain).coerceIn(0f, 24f)

            val mbcBand = DynamicsProcessing.MbcBand(
                comp.enabled,
                20000f,
                comp.attackMs.coerceIn(0.1f, 200f),
                comp.releaseMs.coerceIn(10f, 1000f),
                if (comp.enabled) comp.ratio.coerceIn(1f, 20f) else 1f,
                comp.thresholdDb.coerceIn(-60f, 0f),
                comp.kneeDb.coerceIn(0f, 24f),
                -90f,
                1.0f,
                0f,
                if (comp.enabled) totalMakeup else 0f
            )
            dp.setMbcBandAllChannelsTo(0, mbcBand)
        } catch (e: Exception) {
            Log.e(TAG, "Error applyCompressor: ${e.message}")
        }
    }

    fun applyClarity(clarityPercent: Float) {
        cachedKnobs = cachedKnobs.copy(clarity = clarityPercent)
        val dp = dynamicsProcessing ?: return
        val amount = (clarityPercent.coerceIn(0f, 100f)) / 100f

        try {
            dp.setPostEqBandAllChannelsTo(0, DynamicsProcessing.EqBand(amount > 0f, 280f, -1.8f * amount))
            dp.setPostEqBandAllChannelsTo(1, DynamicsProcessing.EqBand(amount > 0f, 3200f, 3.2f * amount))
            dp.setPostEqBandAllChannelsTo(2, DynamicsProcessing.EqBand(amount > 0f, 7500f, 4.5f * amount))
            dp.setPostEqBandAllChannelsTo(3, DynamicsProcessing.EqBand(amount > 0f, 14000f, 5.5f * amount))
        } catch (e: Exception) {
            Log.e(TAG, "Error applyClarity: ${e.message}")
        }
    }

    /**
     * Real-time 360° Azimuth Panning & Front-to-Rear Pinna Cue:
     * @param leftGainDb Input gain offset for Left channel (-16dB..+2dB)
     * @param rightGainDb Input gain offset for Right channel (-16dB..+2dB)
     * @param rearProximity 0f (front) to 1f (directly behind listener)
     */
    fun applySpatial360Frame(leftGainDb: Float, rightGainDb: Float, rearProximity: Float) {
        val dp = dynamicsProcessing ?: return
        try {
            dp.setInputGainbyChannel(0, leftGainDb.coerceIn(-18f, 3f))
            dp.setInputGainbyChannel(1, rightGainDb.coerceIn(-18f, 3f))

            val rear = rearProximity.coerceIn(0f, 1f)
            dp.setPostEqBandAllChannelsTo(
                4,
                DynamicsProcessing.EqBand(rear > 0.01f, 5500f, -3.5f * rear)
            )
            dp.setPostEqBandAllChannelsTo(
                5,
                DynamicsProcessing.EqBand(rear > 0.01f, 11500f, -4.8f * rear)
            )
        } catch (_: Exception) {
        }
    }

    fun resetSpatial360Cues() {
        applySpatial360Frame(0f, 0f, 0f)
    }

    fun applyLimiter(ceilingDb: Float, driveDb: Float) {
        cachedKnobs = cachedKnobs.copy(limiterCeilingDb = ceilingDb, limiterDriveDb = driveDb)
        val dp = dynamicsProcessing ?: return

        try {
            val limiter = DynamicsProcessing.Limiter(
                true,
                true,
                0,
                0.5f,
                60f,
                20f,
                ceilingDb.coerceIn(-12f, 0f),
                driveDb.coerceIn(0f, 12f)
            )
            dp.setLimiterAllChannelsTo(limiter)
        } catch (e: Exception) {
            Log.e(TAG, "Error applyLimiter: ${e.message}")
        }
    }

    fun release() {
        try {
            dynamicsProcessing?.release()
        } catch (_: Exception) {
        } finally {
            dynamicsProcessing = null
        }
    }
}

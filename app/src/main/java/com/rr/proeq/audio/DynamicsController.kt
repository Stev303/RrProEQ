package com.rr.proeq.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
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

    val isLegacyCompatMode: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.P

    private var api28Delegate: Api28DynamicsDelegate? = null
    private var legacyDelegate: LegacyAudioFxDelegate? = null
    private var isEngineEnabled: Boolean = true

    private var cachedBands: List<EqBandState> = Iso31Bands.createDefaultBands()
    private var cachedCompressor: CompressorState = CompressorState()
    private var cachedKnobs: MasterKnobsState = MasterKnobsState()

    fun attachToSession(audioSessionId: Int): Boolean {
        release()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val delegate = Api28DynamicsDelegate()
            val ok = delegate.attach(
                audioSessionId = audioSessionId,
                enabled = isEngineEnabled,
                bands = cachedBands,
                comp = cachedCompressor,
                knobs = cachedKnobs
            )
            if (ok) {
                api28Delegate = delegate
                true
            } else {
                // Fallback even on Android 9+ if OEM ROM stripped DynamicsProcessing
                val fallback = LegacyAudioFxDelegate()
                val fallbackOk = fallback.attach(
                    audioSessionId = audioSessionId,
                    enabled = isEngineEnabled,
                    bands = cachedBands,
                    comp = cachedCompressor,
                    knobs = cachedKnobs
                )
                if (fallbackOk) legacyDelegate = fallback
                fallbackOk
            }
        } else {
            val legacy = LegacyAudioFxDelegate()
            val ok = legacy.attach(
                audioSessionId = audioSessionId,
                enabled = isEngineEnabled,
                bands = cachedBands,
                comp = cachedCompressor,
                knobs = cachedKnobs
            )
            if (ok) {
                legacyDelegate = legacy
            }
            ok
        }
    }

    fun setEngineEnabled(enabled: Boolean) {
        isEngineEnabled = enabled
        api28Delegate?.setEnabled(enabled)
        legacyDelegate?.setEnabled(enabled)
        if (!enabled) {
            resetSpatial360Cues()
        }
    }

    fun applyAllBands(bands: List<EqBandState>) {
        cachedBands = bands
        api28Delegate?.applyAllBands(bands)
        legacyDelegate?.applyAllBands(bands, cachedKnobs.clarity, 0f)
    }

    fun applyCompressor(comp: CompressorState) {
        cachedCompressor = comp
        api28Delegate?.applyCompressor(comp)
        legacyDelegate?.applyDynamicsAndDrive(comp, cachedKnobs, cachedBands)
    }

    fun applyClarity(clarityPercent: Float) {
        cachedKnobs = cachedKnobs.copy(clarity = clarityPercent)
        api28Delegate?.applyClarity(clarityPercent)
        legacyDelegate?.applyAllBands(cachedBands, clarityPercent, 0f)
    }

    /**
     * Real-time 360° Azimuth Panning & Front-to-Rear Pinna Cue:
     * @param leftGainDb Input gain offset for Left channel (-16dB..+2dB)
     * @param rightGainDb Input gain offset for Right channel (-16dB..+2dB)
     * @param rearProximity 0f (front) to 1f (directly behind listener)
     */
    fun applySpatial360Frame(leftGainDb: Float, rightGainDb: Float, rearProximity: Float) {
        api28Delegate?.applySpatial360Frame(leftGainDb, rightGainDb, rearProximity)
        legacyDelegate?.applySpatial360Frame(cachedBands, cachedKnobs.clarity, rearProximity)
    }

    fun resetSpatial360Cues() {
        applySpatial360Frame(0f, 0f, 0f)
    }

    fun applyLimiter(ceilingDb: Float, driveDb: Float) {
        cachedKnobs = cachedKnobs.copy(limiterCeilingDb = ceilingDb, limiterDriveDb = driveDb)
        api28Delegate?.applyLimiter(ceilingDb, driveDb)
        legacyDelegate?.applyDynamicsAndDrive(cachedCompressor, cachedKnobs, cachedBands)
    }

    fun release() {
        api28Delegate?.release()
        api28Delegate = null
        legacyDelegate?.release()
        legacyDelegate = null
    }

    /**
     * Isolated Android 9+ (API 28+) DynamicsProcessing implementation.
     * Kept in a separate @RequiresApi(28) inner class so ART on Android 7/8 never fails verification.
     */
    @RequiresApi(Build.VERSION_CODES.P)
    private class Api28DynamicsDelegate {
        private var dynamicsProcessing: DynamicsProcessing? = null

        fun attach(
            audioSessionId: Int,
            enabled: Boolean,
            bands: List<EqBandState>,
            comp: CompressorState,
            knobs: MasterKnobsState
        ): Boolean {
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
                    this.enabled = enabled
                }

                applyAllBands(bands)
                applyCompressor(comp)
                applyClarity(knobs.clarity)
                applyLimiter(knobs.limiterCeilingDb, knobs.limiterDriveDb)
                applySpatial360Frame(0f, 0f, 0f)

                Log.i(TAG, "DynamicsProcessing (API 28+) aktif pada sessionId=$audioSessionId")
                true
            } catch (e: Throwable) {
                Log.e(TAG, "Gagal inisialisasi DynamicsProcessing: ${e.message}", e)
                release()
                false
            }
        }

        fun setEnabled(enabled: Boolean) {
            try {
                dynamicsProcessing?.enabled = enabled
            } catch (e: Exception) {
                Log.e(TAG, "Error toggle bypass API 28+: ${e.message}")
            }
        }

        fun applyAllBands(bands: List<EqBandState>) {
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
                Log.e(TAG, "Error applyAllBands API 28+: ${e.message}")
            }
        }

        fun applyCompressor(comp: CompressorState) {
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
                Log.e(TAG, "Error applyCompressor API 28+: ${e.message}")
            }
        }

        fun applyClarity(clarityPercent: Float) {
            val dp = dynamicsProcessing ?: return
            val amount = (clarityPercent.coerceIn(0f, 100f)) / 100f
            try {
                dp.setPostEqBandAllChannelsTo(0, DynamicsProcessing.EqBand(amount > 0f, 280f, -1.8f * amount))
                dp.setPostEqBandAllChannelsTo(1, DynamicsProcessing.EqBand(amount > 0f, 3200f, 3.2f * amount))
                dp.setPostEqBandAllChannelsTo(2, DynamicsProcessing.EqBand(amount > 0f, 7500f, 4.5f * amount))
                dp.setPostEqBandAllChannelsTo(3, DynamicsProcessing.EqBand(amount > 0f, 14000f, 5.5f * amount))
            } catch (e: Exception) {
                Log.e(TAG, "Error applyClarity API 28+: ${e.message}")
            }
        }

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

        fun applyLimiter(ceilingDb: Float, driveDb: Float) {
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
                Log.e(TAG, "Error applyLimiter API 28+: ${e.message}")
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

    /**
     * Android 7.0 & 8.1 (API 24-27) Compatibility Audio Engine.
     * Maps the 31-band ISO curve, Clarity, BassBoost punch, and Makeup/Drive
     * onto standard Equalizer + BassBoost + LoudnessEnhancer hardware effects
     * supported by ColorOS (Oppo) and Funtouch OS (Vivo).
     */
    private class LegacyAudioFxDelegate {
        private var equalizer: Equalizer? = null
        private var bassBoost: BassBoost? = null
        private var loudnessEnhancer: LoudnessEnhancer? = null

        private var minLevelMb: Short = -1500
        private var maxLevelMb: Short = 1500
        private var numHwBands: Short = 0

        fun attach(
            audioSessionId: Int,
            enabled: Boolean,
            bands: List<EqBandState>,
            comp: CompressorState,
            knobs: MasterKnobsState
        ): Boolean {
            var anyAttached = false
            try {
                val eq = Equalizer(PRIORITY, audioSessionId).apply {
                    this.enabled = enabled
                }
                numHwBands = eq.numberOfBands
                val range = eq.bandLevelRange
                if (range != null && range.size >= 2) {
                    minLevelMb = range[0]
                    maxLevelMb = range[1]
                }
                equalizer = eq
                anyAttached = true
                Log.i(TAG, "Legacy Equalizer (Android 7/8 Compat) aktif: $numHwBands band pada sessionId=$audioSessionId")
            } catch (e: Throwable) {
                Log.w(TAG, "Equalizer hardware tidak tersedia: ${e.message}")
            }

            try {
                bassBoost = BassBoost(PRIORITY, audioSessionId).apply {
                    this.enabled = enabled
                }
                anyAttached = true
            } catch (e: Throwable) {
                Log.w(TAG, "BassBoost tidak tersedia pada ROM ini: ${e.message}")
            }

            try {
                loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
                    this.enabled = enabled
                }
                anyAttached = true
            } catch (e: Throwable) {
                Log.w(TAG, "LoudnessEnhancer tidak tersedia pada ROM ini: ${e.message}")
            }

            applyAllBands(bands, knobs.clarity, 0f)
            applyDynamicsAndDrive(comp, knobs, bands)
            return anyAttached
        }

        fun setEnabled(enabled: Boolean) {
            try { equalizer?.enabled = enabled } catch (_: Exception) {}
            try { bassBoost?.enabled = enabled } catch (_: Exception) {}
            try { loudnessEnhancer?.enabled = enabled } catch (_: Exception) {}
        }

        fun applyAllBands(bands: List<EqBandState>, clarityPercent: Float, rearProximity: Float) {
            val eq = equalizer ?: return
            if (numHwBands <= 0) return

            val clarityAmt = (clarityPercent.coerceIn(0f, 100f)) / 100f
            val rearAmt = rearProximity.coerceIn(0f, 1f)

            try {
                for (b in 0 until numHwBands) {
                    val bandIdx = b.toShort()
                    val centerFreqHz = (eq.getCenterFreq(bandIdx) / 1000f).coerceIn(20f, 20000f)
                    var gainDb = Iso31Bands.computeCompositeGain(centerFreqHz, bands)

                    // Fold Clarity high-shelf presence into upper hardware bands
                    if (clarityAmt > 0.01f) {
                        gainDb += when {
                            centerFreqHz < 400f -> -1.4f * clarityAmt
                            centerFreqHz in 2500f..5500f -> 3.0f * clarityAmt
                            centerFreqHz > 5500f -> 4.5f * clarityAmt
                            else -> 0f
                        }
                    }

                    // Fold 360° front-to-rear pinna high-frequency damping
                    if (rearAmt > 0.01f && centerFreqHz >= 4000f) {
                        gainDb -= 4.0f * rearAmt
                    }

                    val targetMb = (gainDb * 100f)
                        .toInt()
                        .coerceIn(minLevelMb.toInt(), maxLevelMb.toInt())
                        .toShort()
                    eq.setBandLevel(bandIdx, targetMb)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error applyAllBands Legacy: ${e.message}")
            }
        }

        fun applySpatial360Frame(bands: List<EqBandState>, clarityPercent: Float, rearProximity: Float) {
            applyAllBands(bands, clarityPercent, rearProximity)
        }

        fun applyDynamicsAndDrive(comp: CompressorState, knobs: MasterKnobsState, bands: List<EqBandState>) {
            // 1. Map sub-bass EQ boost + compressor punch onto hardware BassBoost (0..1000)
            bassBoost?.let { bb ->
                try {
                    if (bb.strengthSupported) {
                        val subGain = listOf(31.5f, 63f, 100f)
                            .map { Iso31Bands.computeCompositeGain(it, bands).coerceAtLeast(0f) }
                            .average()
                            .toFloat()
                        val compPunch = if (comp.enabled) {
                            ((comp.ratio - 1f) * 35f).coerceIn(0f, 250f)
                        } else 0f
                        val strength = ((subGain * 55f) + compPunch).toInt().coerceIn(0, 1000).toShort()
                        bb.setStrength(strength)
                    }
                } catch (_: Exception) {
                }
            }

            // 2. Map Compressor Makeup Gain + Auto-Makeup + Limiter Drive onto LoudnessEnhancer (mB)
            loudnessEnhancer?.let { le ->
                try {
                    val autoGainDb = if (comp.autoMakeup && comp.enabled) {
                        ((-comp.thresholdDb) * (1f - (1f / comp.ratio.coerceAtLeast(1f))) * 0.35f)
                            .coerceIn(0f, 10f)
                    } else 0f
                    val compMakeupDb = if (comp.enabled) (comp.makeupGainDb + autoGainDb) else 0f
                    val driveDb = knobs.limiterDriveDb.coerceIn(0f, 12f)
                    val totalBoostDb = (compMakeupDb + driveDb * 0.7f).coerceIn(0f, 15f)
                    le.setTargetGain((totalBoostDb * 100f).toInt())
                } catch (_: Exception) {
                }
            }
        }

        fun release() {
            try { equalizer?.release() } catch (_: Exception) {}
            try { bassBoost?.release() } catch (_: Exception) {}
            try { loudnessEnhancer?.release() } catch (_: Exception) {}
            equalizer = null
            bassBoost = null
            loudnessEnhancer = null
        }
    }
}

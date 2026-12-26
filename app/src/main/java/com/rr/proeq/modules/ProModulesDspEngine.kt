package com.rr.proeq.modules

import android.media.audiofx.DynamicsProcessing
import android.os.Build
import androidx.annotation.RequiresApi
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Mesin DSP murni Kotlin untuk 6 modul lanjutan RrProEQ Android:
 * 1) Bass Enhancement
 * 2) Analog Warmth
 * 3) Harmonic Generator
 * 4) Punch Control
 * 5) De-Esser
 * 6) Frequency Masking Assistant (analisis kurva EQ lokal tanpa mikrofon / izin tambahan)
 *
 * Aman untuk Android 7 & 8 (minSdk 24) dengan integrasi opsional DynamicsProcessing pada Android 9+ (API 28+).
 */
object ProModulesDspEngine {

    private const val MAX_OFFSET_DB = 12f

    /**
     * Menghitung delta gain per band (31-Band ISO) dari 6 modul.
     * Hasilnya dapat langsung dijumlahkan ke nilai EQ dasar sebelum dikirim ke DynamicsProcessing / Equalizer.
     */
    fun computeEqOffsetsDb(
        state: ProModulesState,
        baseEqDb: Map<Float, Float>
    ): Map<Float, Float> {
        val offsets = LinkedHashMap<Float, Float>(ProModulesConstants.ISO_31_BANDS_HZ.size)
        if (state.bypassAll) {
            for (hz in ProModulesConstants.ISO_31_BANDS_HZ) offsets[hz] = 0f
            return offsets
        }

        val bass = state.bassEnhancement
        val warmth = state.analogWarmth
        val harmonic = state.harmonicGenerator
        val punch = state.punchControl
        val deEsser = state.deEsser
        val maskOffsets = if (state.maskingConfig.enabled) state.appliedMaskingOffsetsDb else emptyMap()

        for (hz in ProModulesConstants.ISO_31_BANDS_HZ) {
            var delta = 0f

            // 1) Bass Enhancement: bell halus di sekitar focusHz + proteksi sub-rumble
            if (bass.enabled && bass.amount > 0f) {
                val amt = bass.amount / 100f
                val peak = gaussOctave(hz, bass.focusHz, sigmaOct = 0.72f)
                delta += peak * (amt * 5.2f)
                if (bass.tightSubGuard && hz < 32f) {
                    delta -= amt * (32f - hz) / 12f * 2.2f
                }
            }

            // 2) Analog Warmth: bobot low-mid + penghalusan high-end ala tape/tube/iron
            if (warmth.enabled && warmth.amount > 0f) {
                val amt = warmth.amount / 100f
                when (warmth.character) {
                    WarmthCharacter.TAPE -> {
                        delta += gaussOctave(hz, 140f, 0.95f) * (amt * 2.1f)
                        if (hz >= 8000f) delta -= smoothHighShelf(hz, 8000f, 20000f) * (amt * 2.4f)
                    }
                    WarmthCharacter.TUBE -> {
                        delta += gaussOctave(hz, 220f, 1.0f) * (amt * 2.4f)
                        delta += gaussOctave(hz, 1400f, 0.85f) * (amt * 0.9f)
                        if (hz >= 10000f) delta -= smoothHighShelf(hz, 10000f, 20000f) * (amt * 1.4f)
                    }
                    WarmthCharacter.TRANSFORMER -> {
                        delta += gaussOctave(hz, 95f, 0.8f) * (amt * 2.5f)
                        delta -= gaussOctave(hz, 380f, 0.55f) * (amt * 0.9f)
                        delta += gaussOctave(hz, 5500f, 0.9f) * (amt * 0.6f)
                    }
                }
            }

            // 3) Harmonic Generator: penguatan presence & air mengikuti oddEvenMix
            if (harmonic.enabled && harmonic.amount > 0f) {
                val amt = harmonic.amount / 100f
                val oddRatio = harmonic.oddEvenMix / 100f
                val evenGain = gaussOctave(hz, harmonic.focusHz, 0.85f) * (1f - 0.35f * oddRatio)
                val oddGain = gaussOctave(hz, (harmonic.focusHz * 1.45f).coerceAtMost(14000f), 0.62f) * oddRatio
                delta += (evenGain * 3.8f + oddGain * 2.8f) * amt
            }

            // 4) Punch Control: artikulasi transient (kick/snare kontras vs low-mid mud)
            if (punch.enabled && punch.amount > 0f) {
                val amt = punch.amount / 100f
                when (punch.mode) {
                    PunchMode.TIGHT_PUNCH -> {
                        delta += gaussOctave(hz, 100f, 0.55f) * (amt * 2.0f)
                        delta -= gaussOctave(hz, 290f, 0.55f) * (amt * 1.5f)
                        delta += gaussOctave(hz, 2800f, 0.65f) * (amt * 1.4f)
                    }
                    PunchMode.DRUM_SNAP -> {
                        delta += gaussOctave(hz, 78f, 0.5f) * (amt * 2.4f)
                        delta -= gaussOctave(hz, 340f, 0.5f) * (amt * 1.8f)
                        delta += gaussOctave(hz, 4200f, 0.6f) * (amt * 2.1f)
                    }
                    PunchMode.SOFT_GLUE -> {
                        delta += gaussOctave(hz, 125f, 0.75f) * (amt * 1.1f)
                        delta += gaussOctave(hz, 1800f, 0.85f) * (amt * 0.8f)
                    }
                }
            }

            // 5) De-Esser: peredaman terfokus di sekitar frekuensi sibilance 4-9 kHz
            if (deEsser.enabled && deEsser.amount > 0f) {
                val amt = deEsser.amount / 100f
                val sigma = if (deEsser.width == DeEsserWidth.NARROW) 0.34f else 0.58f
                val baseBoost = max(0f, (baseEqDb[hz] ?: 0f) + delta)
                // Makin tinggi boost sibilance, makin dalam peredaman adaptifnya
                val adaptiveFactor = 1f + (baseBoost / 9f).coerceIn(0f, 0.65f)
                delta -= gaussOctave(hz, deEsser.frequencyHz, sigma) * (amt * 4.8f * adaptiveFactor)
            }

            // 6) Frequency Masking Assistant: offset trim negatif hasil pemindaian kurva
            delta += maskOffsets[hz] ?: 0f

            offsets[hz] = round1(delta.coerceIn(-MAX_OFFSET_DB, MAX_OFFSET_DB))
        }

        return offsets
    }

    /** Menghasilkan parameter kompresor multiband / limiter untuk Android 9+ (DynamicsProcessing) */
    fun computeDynamicsHint(state: ProModulesState): DynamicsHint {
        if (state.bypassAll) return DynamicsHint()

        val bassAmt = if (state.bassEnhancement.enabled) state.bassEnhancement.amount / 100f else 0f
        val punchAmt = if (state.punchControl.enabled) state.punchControl.amount / 100f else 0f
        val deAmt = if (state.deEsser.enabled) state.deEsser.amount / 100f else 0f

        val lowRatio = 1.0f + bassAmt * 1.6f + punchAmt * 0.9f
        val midRatio = when (state.punchControl.mode) {
            PunchMode.SOFT_GLUE -> 1.0f + punchAmt * 1.8f
            PunchMode.DRUM_SNAP -> 1.0f + punchAmt * 1.2f
            PunchMode.TIGHT_PUNCH -> 1.0f + punchAmt * 1.4f
        }
        val highRatio = 1.0f + deAmt * 3.8f
        val ceiling = if (state.maskingConfig.autoSafeClamp) -1.0f else -0.3f

        val mbc = state.multibandCompressor
        return DynamicsHint(
            lowBandRatio = round1((if (mbc.enabled) mbc.lowRatio else lowRatio).coerceIn(1f, 12f)),
            midBandRatio = round1((if (mbc.enabled) mbc.midRatio else midRatio).coerceIn(1f, 12f)),
            highBandRatio = round1((if (mbc.enabled) mbc.highRatio else highRatio).coerceIn(1f, 12f)),
            lowBandThresholdDb = round1((if (mbc.enabled) mbc.lowThresholdDb else -14f - bassAmt * 10f).coerceIn(-40f, 0f)),
            midBandThresholdDb = round1((if (mbc.enabled) mbc.midThresholdDb else -15f - punchAmt * 8f).coerceIn(-40f, 0f)),
            highBandThresholdDb = round1((if (mbc.enabled) mbc.highThresholdDb else -12f - deAmt * 14f).coerceIn(-40f, 0f)),
            deEsserThresholdDb = round1((-10f - deAmt * 18f).coerceIn(-38f, -4f)),
            deEsserRatio = round1((1.0f + deAmt * 5.0f).coerceIn(1f, 8f)),
            punchAttackMs = state.punchControl.attackMs.coerceIn(2f, 60f),
            punchReleaseMs = state.punchControl.releaseMs.coerceIn(35f, 400f),
            limiterCeilingDb = ceiling
        )
    }

    /**
     * Helper opsional untuk Android 9+ (API 28+): menerapkan DynamicsHint ke MBC (3 band: Low, Mid, High)
     * dan limiter DynamicsProcessing milik RrProEQ.
     */
    @RequiresApi(Build.VERSION_CODES.P)
    fun applyHintToDynamicsProcessing(
        dp: DynamicsProcessing,
        hint: DynamicsHint,
        channelIndex: Int = 0,
        mbcBandCount: Int = 3
    ) {
        // Menggunakan API resmi DynamicsProcessing (API 28+): getMbcBandByChannelIndex / getLimiterByChannelIndex
        if (mbcBandCount >= 3) {
            runCatching {
                val low = dp.getMbcBandByChannelIndex(channelIndex, 0).apply {
                    isEnabled = hint.lowBandRatio > 1.05f
                    threshold = hint.lowBandThresholdDb
                    ratio = hint.lowBandRatio
                    attackTime = hint.punchAttackMs
                    releaseTime = hint.punchReleaseMs
                }
                dp.setMbcBandAllChannelsTo(0, low)
            }
            runCatching {
                val mid = dp.getMbcBandByChannelIndex(channelIndex, 1).apply {
                    isEnabled = hint.midBandRatio > 1.05f
                    threshold = hint.midBandThresholdDb
                    ratio = hint.midBandRatio
                    attackTime = hint.punchAttackMs
                    releaseTime = hint.punchReleaseMs
                }
                dp.setMbcBandAllChannelsTo(1, mid)
            }
            runCatching {
                val high = dp.getMbcBandByChannelIndex(channelIndex, 2).apply {
                    isEnabled = hint.highBandRatio > 1.05f
                    threshold = hint.highBandThresholdDb
                    ratio = hint.highBandRatio
                    attackTime = 4f
                    releaseTime = 55f
                }
                dp.setMbcBandAllChannelsTo(2, high)
            }
        }
        runCatching {
            val limiter = dp.getLimiterByChannelIndex(channelIndex).apply {
                isEnabled = true
                threshold = hint.limiterCeilingDb
                ratio = 10f
                attackTime = 1.5f
                releaseTime = 60f
            }
            dp.setLimiterAllChannelsTo(limiter)
        }
    }

    /**
     * Frequency Masking Assistant (100% lokal dari kurva 31-band + boost modul aktif).
     * Berjalan sepenuhnya di perangkat dari kurva EQ aktif tanpa izin tambahan.
     */
    fun analyzeFrequencyMasking(
        baseEqDb: Map<Float, Float>,
        state: ProModulesState
    ): List<MaskingConflict> {
        val noMaskState = state.copy(appliedMaskingOffsetsDb = emptyMap())
        val modOffsets = computeEqOffsetsDb(noMaskState, baseEqDb)
        val combined = LinkedHashMap<Float, Float>(ProModulesConstants.ISO_31_BANDS_HZ.size)
        for (hz in ProModulesConstants.ISO_31_BANDS_HZ) {
            combined[hz] = (baseEqDb[hz] ?: 0f) + (modOffsets[hz] ?: 0f)
        }

        fun avg(vararg hz: Float): Float {
            var sum = 0.0
            var count = 0
            for (freq in hz) {
                val v = combined[freq]
                if (v != null) {
                    sum += v.toDouble()
                    count++
                }
            }
            return if (count == 0) 0f else (sum / count).toFloat()
        }

        // Semakin tinggi sensitivity (10..100), semakin ketat ambang deteksinya
        val sensFactor = 1.45f - (state.maskingConfig.sensitivity / 100f) * 0.75f
        val maxCut = state.maskingConfig.maxCutDb.coerceIn(1f, 7.5f)
        val conflicts = mutableListOf<MaskingConflict>()

        val midRef = avg(500f, 630f, 800f, 1000f, 1250f, 1600f)
        val subBass = avg(31.5f, 40f, 50f, 63f, 80f)
        val lowMid = avg(200f, 250f, 315f, 400f)
        val vocalBox = avg(400f, 500f, 630f, 800f)
        val harshMid = avg(2500f, 3150f, 4000f)
        val sibilance = avg(5000f, 6300f, 8000f)

        // 1) Sub-bass boom menutupi detail low-mid
        val subExcess = subBass - avg(125f, 160f, 200f)
        if (subExcess > 3.2f * sensFactor || subBass > 5.5f * sensFactor) {
            val cut = min(maxCut, max(1.2f, subExcess * 0.52f))
            conflicts += MaskingConflict(
                id = "sub_mud_overlap",
                title = "Sub-Bass Berlebih",
                rangeLabel = "40-80 Hz",
                centerBandHz = 63f,
                affectedBandsHz = listOf(40f, 50f, 63f, 80f),
                severity = severityOf(subExcess, 3.8f, 6.0f),
                suggestedCutDb = round1(-cut),
                description = "Energi sub-bass terlalu tinggi sehingga berpotensi menutupi definisi kick dan vokal bawah."
            )
        }

        // 2) Penumpukan muddy di 200-400 Hz
        val mudExcess = lowMid - midRef
        if (mudExcess > 2.2f * sensFactor || lowMid > 3.2f * sensFactor) {
            val cut = min(maxCut, max(1.4f, mudExcess * 0.65f + 0.6f))
            conflicts += MaskingConflict(
                id = "muddy_low_mid",
                title = "Tumpukan Low-Mid (Muddy)",
                rangeLabel = "200-400 Hz",
                centerBandHz = 250f,
                affectedBandsHz = listOf(200f, 250f, 315f, 400f),
                severity = severityOf(mudExcess, 2.8f, 5.0f),
                suggestedCutDb = round1(-cut),
                description = "Area bass-warmth menumpuk dan membuat suara terdengar mendem atau keruh."
            )
        }

        // 3) Boxiness menutupi kejelasan vokal
        if (state.maskingConfig.protectVocals) {
            val boxExcess = vocalBox - avg(1250f, 1600f, 2000f)
            if (boxExcess > 2.4f * sensFactor && vocalBox > 1.8f) {
                val cut = min(maxCut * 0.85f, max(1.0f, boxExcess * 0.55f))
                conflicts += MaskingConflict(
                    id = "vocal_masking_mid",
                    title = "Masking Ruang Vokal",
                    rangeLabel = "400-800 Hz",
                    centerBandHz = 500f,
                    affectedBandsHz = listOf(400f, 500f, 630f),
                    severity = severityOf(boxExcess, 3.0f, 4.8f),
                    suggestedCutDb = round1(-cut),
                    description = "Frekuensi tengah bawah terlalu tebal dan mengaburkan artikulasi vokal utama."
                )
            }
        }

        // 4) Kekasaran (harshness) 2.5-4 kHz
        val harshExcess = harshMid - midRef
        if (harshExcess > 2.5f * sensFactor || harshMid > 4.2f * sensFactor) {
            val cut = min(maxCut, max(1.1f, harshExcess * 0.55f + 0.5f))
            conflicts += MaskingConflict(
                id = "harsh_upper_mid",
                title = "Benturan Upper-Mid (Tajam)",
                rangeLabel = "2.5-4 kHz",
                centerBandHz = 3150f,
                affectedBandsHz = listOf(2500f, 3150f, 4000f),
                severity = severityOf(harshExcess, 3.2f, 5.2f),
                suggestedCutDb = round1(-cut),
                description = "Area kehadiran vokal & harmonic generator bertumpuk; berisiko terasa menusuk telinga."
            )
        }

        // 5) Tumpukan sibilance 5-8 kHz
        val sibExcess = sibilance - midRef
        if (sibExcess > 2.2f * sensFactor || sibilance > 4.0f * sensFactor) {
            val cut = min(maxCut, max(1.2f, sibExcess * 0.58f + 0.5f))
            conflicts += MaskingConflict(
                id = "sibilance_clash",
                title = "Desis / Sibilance Tinggi",
                rangeLabel = "5-8 kHz",
                centerBandHz = 6300f,
                affectedBandsHz = listOf(5000f, 6300f, 8000f),
                severity = severityOf(sibExcess, 2.8f, 4.8f),
                suggestedCutDb = round1(-cut),
                description = "Penguatan treble tinggi bertumpuk. Disarankan trim halus atau menaikkan De-Esser.",
                recommendDeEsser = true
            )
        }

        return conflicts
    }

    /** Membentuk peta offset negatif 31-band ISO untuk memperbaiki semua konflik yang terdeteksi */
    fun buildMaskingFixOffsets(
        conflicts: List<MaskingConflict>,
        config: FrequencyMaskingConfig
    ): Map<Float, Float> {
        val result = LinkedHashMap<Float, Float>()
        val maxCut = config.maxCutDb.coerceIn(1f, 7.5f)
        for (conflict in conflicts) {
            for (hz in conflict.affectedBandsHz) {
                val weight = if (hz == conflict.centerBandHz) 1.0f else 0.7f
                val prev = result[hz] ?: 0f
                val next = (prev + conflict.suggestedCutDb * weight).coerceAtLeast(-maxCut)
                result[hz] = round1(next)
            }
        }
        return result
    }

    /** Nilai indikator visual LED pada panel analog studio rack */
    fun buildMeterReadings(
        baseEqDb: Map<Float, Float>,
        state: ProModulesState
    ): ProModuleMeters {
        if (state.bypassAll) {
            return ProModuleMeters(
                maskingConflictCount = state.detectedConflicts.size,
                maskingAppliedActive = false
            )
        }
        val offsets = computeEqOffsetsDb(state, baseEqDb)
        val peak = offsets.values.maxOrNull() ?: 0f
        val bassDrive = if (state.bassEnhancement.enabled) state.bassEnhancement.amount else 0f
        val warmthSat = if (state.analogWarmth.enabled) {
            val mult = when (state.analogWarmth.character) {
                WarmthCharacter.TAPE -> 0.92f
                WarmthCharacter.TUBE -> 1.0f
                WarmthCharacter.TRANSFORMER -> 0.85f
            }
            (state.analogWarmth.amount * mult).coerceIn(0f, 100f)
        } else 0f
        val harmonicSheen = if (state.harmonicGenerator.enabled) state.harmonicGenerator.amount else 0f
        val punchDelta = if (state.punchControl.enabled) state.punchControl.amount else 0f
        val deEsserGr = if (state.deEsser.enabled && state.deEsser.amount > 0f) {
            val boostAtDe = max(0f, (baseEqDb[nearestBand(state.deEsser.frequencyHz)] ?: 0f))
            round1(((state.deEsser.amount / 100f) * (3.8f + boostAtDe * 0.45f)).coerceIn(0f, 9f))
        } else 0f

        return ProModuleMeters(
            bassDrivePct = round1(bassDrive),
            warmthSatPct = round1(warmthSat),
            harmonicSheenPct = round1(harmonicSheen),
            punchDeltaPct = round1(punchDelta),
            deEsserGrDb = deEsserGr,
            maskingConflictCount = state.detectedConflicts.size,
            maskingAppliedActive = state.appliedMaskingOffsetsDb.isNotEmpty() && state.maskingConfig.enabled,
            peakOffsetDb = round1(peak)
        )
    }

    /**
     * Prosesor sampel PCM floating-point siap pakai (bila suatu saat audio diproses per-buffer).
     * Bebas alokasi objek per sampel dan tetap stabil terhadap clipping.
     */
    class RealtimePcmProcessor(sampleRateHz: Int = 44100) {
        private var sampleRate = sampleRateHz.coerceAtLeast(8000)
        private var lpBass = 0f
        private var lpSub = 0f
        private var envFast = 0f
        private var envSlow = 0f
        private var lpHigh = 0f
        private var lpDeEss = 0f
        private var evenDc = 0f
        private var envSib = 0f
        private var deGain = 1f

        fun setSampleRate(sampleRateHz: Int) {
            sampleRate = sampleRateHz.coerceAtLeast(8000)
        }

        fun reset() {
            lpBass = 0f; lpSub = 0f
            envFast = 0f; envSlow = 0f
            lpHigh = 0f; lpDeEss = 0f; evenDc = 0f
            envSib = 0f; deGain = 1f
        }

        fun processInPlace(buffer: FloatArray, state: ProModulesState) {
            if (state.bypassAll) return
            val sr = sampleRate.toFloat()

            val bassOn = state.bassEnhancement.enabled && state.bassEnhancement.amount > 0f
            val bassAmt = state.bassEnhancement.amount / 100f
            val bassAlpha = onePoleAlpha(state.bassEnhancement.focusHz.coerceIn(35f, 120f), sr)
            val subAlpha = onePoleAlpha(28f, sr)

            val warmthOn = state.analogWarmth.enabled && state.analogWarmth.amount > 0f
            val warmthDrive = 1f + (state.analogWarmth.amount / 100f) * 2.2f
            val warmthMix = (state.analogWarmth.amount / 100f) * 0.55f

            val harmOn = state.harmonicGenerator.enabled && state.harmonicGenerator.amount > 0f
            val harmAmt = (state.harmonicGenerator.amount / 100f) * 0.35f
            val harmOdd = state.harmonicGenerator.oddEvenMix / 100f
            val harmAlpha = onePoleAlpha(state.harmonicGenerator.focusHz.coerceIn(1200f, 10000f), sr)

            val punchOn = state.punchControl.enabled && state.punchControl.amount > 0f
            val punchAmt = (state.punchControl.amount / 100f) * 0.9f
            val atkCoeff = exp(-1f / (max(2f, state.punchControl.attackMs) * 0.001f * sr))
            val relCoeff = exp(-1f / (max(35f, state.punchControl.releaseMs) * 0.001f * sr))

            val deOn = state.deEsser.enabled && state.deEsser.amount > 0f
            val deAmt = state.deEsser.amount / 100f
            val deAlpha = onePoleAlpha(state.deEsser.frequencyHz.coerceIn(4000f, 9000f), sr)
            val evenDcAlpha = onePoleAlpha(12f, sr)
            val deThreshold = 0.28f - deAmt * 0.16f

            for (i in buffer.indices) {
                var x = buffer[i]

                // 1) Bass Enhancement (sub harmonic synthesis + optional sub-rumble guard)
                if (bassOn) {
                    lpBass += bassAlpha * (x - lpBass)
                    val subHarm = sin((lpBass * PI).toDouble()).toFloat() * bassAmt * 0.28f
                    var b = lpBass * (bassAmt * 0.45f) + subHarm
                    if (state.bassEnhancement.tightSubGuard) {
                        lpSub += subAlpha * (b - lpSub)
                        b -= lpSub
                    }
                    x += b
                }

                // 2) Analog Warmth (soft saturation curve)
                if (warmthOn) {
                    val sat = when (state.analogWarmth.character) {
                        WarmthCharacter.TAPE -> tanh((x * warmthDrive).toDouble()).toFloat() / tanh(warmthDrive.toDouble()).toFloat()
                        WarmthCharacter.TUBE -> {
                            val shaped = x * warmthDrive + 0.18f * (x * x)
                            tanh(shaped.toDouble()).toFloat()
                        }
                        WarmthCharacter.TRANSFORMER -> {
                            val shaped = x * (warmthDrive * 0.9f) - 0.1f * (x * x * x)
                            tanh(shaped.toDouble()).toFloat()
                        }
                    }
                    x = x * (1f - warmthMix) + sat * warmthMix
                }

                // 3) Harmonic Generator (even 2nd + odd 3rd order exciter on high-passed band)
                if (harmOn) {
                    lpHigh += harmAlpha * (x - lpHigh)
                    val hi = x - lpHigh
                    // True second-order component with its DC offset removed, plus third-order odd harmonic.
                    val evenRaw = hi * hi
                    evenDc += evenDcAlpha * (evenRaw - evenDc)
                    val evenH = evenRaw - evenDc
                    val oddH = hi * hi * hi * 1.8f
                    x += (evenH * (1f - harmOdd) + oddH * harmOdd) * harmAmt
                }

                // 4) Punch Control (transient envelope differential)
                if (punchOn) {
                    val rect = abs(x)
                    envFast = atkCoeff * envFast + (1f - atkCoeff) * rect
                    envSlow = relCoeff * envSlow + (1f - relCoeff) * rect
                    val transient = (envFast - envSlow).coerceIn(-0.4f, 0.5f)
                    x *= (1f + transient * punchAmt).coerceIn(0.65f, 1.45f)
                }

                // 5) De-Esser (high-band envelope ducking)
                if (deOn) {
                    // Keep a dedicated detector filter: De-Esser must work even when Harmonic Generator is bypassed.
                    lpDeEss += deAlpha * (x - lpDeEss)
                    val sBand = x - lpDeEss
                    val sAbs = abs(sBand)
                    envSib = 0.92f * envSib + 0.08f * sAbs
                    val targetGain = if (envSib > deThreshold) {
                        (1f - deAmt * min(0.68f, (envSib - deThreshold) * 2.5f)).coerceIn(0.32f, 1f)
                    } else 1f
                    deGain = 0.95f * deGain + 0.05f * targetGain
                    x = lpDeEss + sBand * deGain
                }

                // Safe soft clip guard
                buffer[i] = x.coerceIn(-1f, 1f)
            }
        }
    }

    private fun onePoleAlpha(cutoffHz: Float, sampleRateHz: Float): Float {
        val omega = 2.0 * PI * cutoffHz.toDouble() / sampleRateHz.toDouble()
        return (1.0 - exp(-omega)).toFloat().coerceIn(0.001f, 0.99f)
    }

    private fun gaussOctave(freqHz: Float, centerHz: Float, sigmaOct: Float): Float {
        val octDist = (ln(freqHz.toDouble() / centerHz.toDouble()) / ln(2.0)).toFloat()
        val z = octDist / sigmaOct
        return exp(-0.5f * z * z)
    }

    private fun smoothHighShelf(freqHz: Float, startHz: Float, endHz: Float): Float {
        val t = ((ln(freqHz.toDouble() / startHz.toDouble())) / (ln(endHz.toDouble() / startHz.toDouble()))).toFloat()
        return t.coerceIn(0f, 1f)
    }

    private fun severityOf(excess: Float, med: Float, high: Float): MaskingSeverity = when {
        excess >= high -> MaskingSeverity.HIGH
        excess >= med -> MaskingSeverity.MEDIUM
        else -> MaskingSeverity.LOW
    }

    private fun nearestBand(hz: Float): Float =
        ProModulesConstants.ISO_31_BANDS_HZ.minByOrNull { abs(it - hz) } ?: 6300f

    private fun round1(v: Float): Float = (v * 10f).roundToInt() / 10f
}

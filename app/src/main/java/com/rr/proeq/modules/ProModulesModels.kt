package com.rr.proeq.modules

import org.json.JSONObject

object ProModulesConstants {
    val ISO_31_BANDS_HZ = floatArrayOf(
        20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f,
        200f, 250f, 315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f,
        2000f, 2500f, 3150f, 4000f, 5000f, 6300f, 8000f, 10000f, 12500f, 16000f, 20000f
    )

    fun formatFreqKey(hz: Float): String =
        if (hz % 1f == 0f) hz.toInt().toString() else hz.toString()

    fun emptyBandMap(): Map<Float, Float> {
        val map = LinkedHashMap<Float, Float>(ISO_31_BANDS_HZ.size)
        for (hz in ISO_31_BANDS_HZ) map[hz] = 0f
        return map
    }
}

enum class WarmthCharacter(val key: String, val label: String) {
    TAPE("tape", "Tape"),
    TUBE("tube", "Tube"),
    TRANSFORMER("transformer", "Iron");

    companion object {
        fun fromKey(raw: String?): WarmthCharacter =
            values().firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: TAPE
    }
}

enum class PunchMode(val key: String, val label: String) {
    TIGHT_PUNCH("tight", "Tight"),
    DRUM_SNAP("snap", "Snap"),
    SOFT_GLUE("glue", "Glue");

    companion object {
        fun fromKey(raw: String?): PunchMode =
            values().firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: TIGHT_PUNCH
    }
}

enum class DeEsserWidth(val key: String, val label: String) {
    NARROW("narrow", "Narrow"),
    WIDE("wide", "Wide");

    companion object {
        fun fromKey(raw: String?): DeEsserWidth =
            values().firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: NARROW
    }
}

enum class MaskingSeverity(val key: String, val label: String) {
    LOW("low", "Ringan"),
    MEDIUM("medium", "Sedang"),
    HIGH("high", "Tinggi")
}

data class BassEnhancementConfig(
    val enabled: Boolean = false,
    val amount: Float = 0f,        // 0..100 %
    val focusHz: Float = 63f,      // 35..120 Hz
    val tightSubGuard: Boolean = true
)

data class AnalogWarmthConfig(
    val enabled: Boolean = false,
    val amount: Float = 0f,        // 0..100 %
    val character: WarmthCharacter = WarmthCharacter.TAPE
)

data class HarmonicGeneratorConfig(
    val enabled: Boolean = false,
    val amount: Float = 0f,        // 0..100 %
    val focusHz: Float = 3200f,    // 1200..10000 Hz
    val oddEvenMix: Float = 35f    // 0 = even hangat, 100 = odd tajam
)

data class PunchControlConfig(
    val enabled: Boolean = false,
    val amount: Float = 0f,        // 0..100 %
    val attackMs: Float = 18f,     // 2..60 ms
    val releaseMs: Float = 110f,   // 35..400 ms
    val mode: PunchMode = PunchMode.TIGHT_PUNCH
)

data class DeEsserConfig(
    val enabled: Boolean = false,
    val amount: Float = 0f,        // 0..100 %
    val frequencyHz: Float = 6300f,// 4000..9000 Hz
    val width: DeEsserWidth = DeEsserWidth.NARROW
)

data class MultibandCompressorConfig(
    val enabled: Boolean = false,
    val lowThresholdDb: Float = -18f,
    val lowRatio: Float = 2.5f,
    val midThresholdDb: Float = -18f,
    val midRatio: Float = 2.0f,
    val highThresholdDb: Float = -16f,
    val highRatio: Float = 2.0f
)

data class FrequencyMaskingConfig(
    val enabled: Boolean = true,
    val sensitivity: Float = 55f,  // 10..100 %
    val maxCutDb: Float = 4.5f,    // 1..7.5 dB
    val protectVocals: Boolean = true,
    val autoSafeClamp: Boolean = true
)

data class MaskingConflict(
    val id: String,
    val title: String,
    val rangeLabel: String,
    val centerBandHz: Float,
    val affectedBandsHz: List<Float>,
    val severity: MaskingSeverity,
    val suggestedCutDb: Float,
    val description: String,
    val recommendDeEsser: Boolean = false
)

data class ProModuleMeters(
    val bassDrivePct: Float = 0f,
    val warmthSatPct: Float = 0f,
    val harmonicSheenPct: Float = 0f,
    val punchDeltaPct: Float = 0f,
    val deEsserGrDb: Float = 0f,
    val maskingConflictCount: Int = 0,
    val maskingAppliedActive: Boolean = false,
    val peakOffsetDb: Float = 0f
)

data class DynamicsHint(
    val lowBandRatio: Float = 1.0f,
    val midBandRatio: Float = 1.0f,
    val highBandRatio: Float = 1.0f,
    val lowBandThresholdDb: Float = -18f,
    val midBandThresholdDb: Float = -18f,
    val highBandThresholdDb: Float = -16f,
    val deEsserThresholdDb: Float = -14f,
    val deEsserRatio: Float = 1.0f,
    val punchAttackMs: Float = 18f,
    val punchReleaseMs: Float = 110f,
    val limiterCeilingDb: Float = -0.6f
)

data class ProModulesState(
    val bypassAll: Boolean = false,
    val bassEnhancement: BassEnhancementConfig = BassEnhancementConfig(),
    val analogWarmth: AnalogWarmthConfig = AnalogWarmthConfig(),
    val harmonicGenerator: HarmonicGeneratorConfig = HarmonicGeneratorConfig(),
    val punchControl: PunchControlConfig = PunchControlConfig(),
    val deEsser: DeEsserConfig = DeEsserConfig(),
    val multibandCompressor: MultibandCompressorConfig = MultibandCompressorConfig(),
    val maskingConfig: FrequencyMaskingConfig = FrequencyMaskingConfig(),
    val detectedConflicts: List<MaskingConflict> = emptyList(),
    val appliedMaskingOffsetsDb: Map<Float, Float> = emptyMap(),
    val lastScanDone: Boolean = false
) {
    /** Ekspor JSON terstruktur (siap disatukan dengan skema preset lokal RrProEQ) */
    fun toJson(prettyIndent: Int = 2): String {
        val obj = toJsonObject()
        return if (prettyIndent > 0) obj.toString(prettyIndent) else obj.toString()
    }

    fun toJsonObject(): JSONObject {
        val maskingOffsets = JSONObject()
        for ((hz, db) in appliedMaskingOffsetsDb) {
            maskingOffsets.put(ProModulesConstants.formatFreqKey(hz), db.toDouble())
        }
        return JSONObject().apply {
            put("bypass_all", bypassAll)
            put("bass_enhancement", JSONObject().apply {
                put("enabled", bassEnhancement.enabled)
                put("amount", bassEnhancement.amount.toDouble())
                put("focus_hz", bassEnhancement.focusHz.toDouble())
                put("tight_sub_guard", bassEnhancement.tightSubGuard)
            })
            put("analog_warmth", JSONObject().apply {
                put("enabled", analogWarmth.enabled)
                put("amount", analogWarmth.amount.toDouble())
                put("character", analogWarmth.character.key)
            })
            put("harmonic_generator", JSONObject().apply {
                put("enabled", harmonicGenerator.enabled)
                put("amount", harmonicGenerator.amount.toDouble())
                put("focus_hz", harmonicGenerator.focusHz.toDouble())
                put("odd_even_mix", harmonicGenerator.oddEvenMix.toDouble())
            })
            put("punch_control", JSONObject().apply {
                put("enabled", punchControl.enabled)
                put("amount", punchControl.amount.toDouble())
                put("attack_ms", punchControl.attackMs.toDouble())
                put("release_ms", punchControl.releaseMs.toDouble())
                put("mode", punchControl.mode.key)
            })
            put("de_esser", JSONObject().apply {
                put("enabled", deEsser.enabled)
                put("amount", deEsser.amount.toDouble())
                put("frequency_hz", deEsser.frequencyHz.toDouble())
                put("width", deEsser.width.key)
            })
            put("multiband_compressor", JSONObject().apply {
                put("enabled", multibandCompressor.enabled)
                put("low_threshold_db", multibandCompressor.lowThresholdDb.toDouble())
                put("low_ratio", multibandCompressor.lowRatio.toDouble())
                put("mid_threshold_db", multibandCompressor.midThresholdDb.toDouble())
                put("mid_ratio", multibandCompressor.midRatio.toDouble())
                put("high_threshold_db", multibandCompressor.highThresholdDb.toDouble())
                put("high_ratio", multibandCompressor.highRatio.toDouble())
            })
            put("frequency_masking_assistant", JSONObject().apply {
                put("enabled", maskingConfig.enabled)
                put("sensitivity", maskingConfig.sensitivity.toDouble())
                put("max_cut_db", maskingConfig.maxCutDb.toDouble())
                put("protect_vocals", maskingConfig.protectVocals)
                put("auto_safe_clamp", maskingConfig.autoSafeClamp)
                put("applied_offsets_db", maskingOffsets)
            })
        }
    }

    companion object {
        private fun finite(v: Double, fallback: Double): Double = if (v.isFinite()) v else fallback

        /**
         * Menerima baik format bersarang (`pro_modules`) maupun format flat dari
         * Gemini AI Preset Bridge (`modules.bass_enhancement`, dsb.).
         */
        fun fromJson(rawJson: String, fallback: ProModulesState = ProModulesState()): ProModulesState {
            var cleaned = rawJson
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val first = cleaned.indexOf('{')
            val last = cleaned.lastIndexOf('}')
            if (first >= 0 && last > first) {
                cleaned = cleaned.substring(first, last + 1)
            }

            val root = JSONObject(cleaned)
            val src = root.optJSONObject("pro_modules")
                ?: root.optJSONObject("modules")
                ?: root

            val bassObj = src.optJSONObject("bass_enhancement")
            val bassAmt = when {
                bassObj != null -> finite(bassObj.optDouble("amount", 0.0), 0.0).toFloat()
                src.has("bass_enhancement") -> finite(src.optDouble("bass_enhancement", 0.0), 0.0).toFloat()
                else -> fallback.bassEnhancement.amount
            }.coerceIn(0f, 100f)

            val warmthObj = src.optJSONObject("analog_warmth")
            val warmthAmt = when {
                warmthObj != null -> finite(warmthObj.optDouble("amount", 0.0), 0.0).toFloat()
                src.has("analog_warmth") -> finite(src.optDouble("analog_warmth", 0.0), 0.0).toFloat()
                else -> fallback.analogWarmth.amount
            }.coerceIn(0f, 100f)

            val harmObj = src.optJSONObject("harmonic_generator")
            val harmAmt = when {
                harmObj != null -> finite(harmObj.optDouble("amount", 0.0), 0.0).toFloat()
                src.has("harmonic_generator") -> finite(src.optDouble("harmonic_generator", 0.0), 0.0).toFloat()
                else -> fallback.harmonicGenerator.amount
            }.coerceIn(0f, 100f)

            val punchObj = src.optJSONObject("punch_control")
            val punchAmt = when {
                punchObj != null -> finite(punchObj.optDouble("amount", 0.0), 0.0).toFloat()
                src.has("punch_control") -> finite(src.optDouble("punch_control", 0.0), 0.0).toFloat()
                else -> fallback.punchControl.amount
            }.coerceIn(0f, 100f)

            val deObj = src.optJSONObject("de_esser")
            val deAmt = when {
                deObj != null -> finite(deObj.optDouble("amount", 0.0), 0.0).toFloat()
                src.has("de_esser") -> finite(src.optDouble("de_esser", 0.0), 0.0).toFloat()
                else -> fallback.deEsser.amount
            }.coerceIn(0f, 100f)

            val mbcObj = src.optJSONObject("multiband_compressor")
            val maskObj = src.optJSONObject("frequency_masking_assistant")
                ?: src.optJSONObject("masking_assistant")
            val maskEnabled = when {
                maskObj != null -> maskObj.optBoolean("enabled", fallback.maskingConfig.enabled)
                src.has("masking_assistant") -> src.optBoolean("masking_assistant", fallback.maskingConfig.enabled)
                else -> fallback.maskingConfig.enabled
            }

            val parsedOffsets = LinkedHashMap<Float, Float>()
            val offJson = maskObj?.optJSONObject("applied_offsets_db")
            if (offJson != null) {
                for (hz in ProModulesConstants.ISO_31_BANDS_HZ) {
                    val key = ProModulesConstants.formatFreqKey(hz)
                    if (offJson.has(key)) {
                        val db = finite(offJson.optDouble(key, 0.0), 0.0).toFloat().coerceIn(-9f, 0f)
                        if (db != 0f) parsedOffsets[hz] = db
                    }
                }
            }

            return fallback.copy(
                bypassAll = src.optBoolean("bypass_all", fallback.bypassAll),
                bassEnhancement = BassEnhancementConfig(
                    enabled = bassObj?.optBoolean("enabled", bassAmt > 0f) ?: (bassAmt > 0f),
                    amount = bassAmt,
                    focusHz = finite(bassObj?.optDouble("focus_hz", fallback.bassEnhancement.focusHz.toDouble()) ?: fallback.bassEnhancement.focusHz.toDouble(), 63.0).toFloat().coerceIn(35f, 120f),
                    tightSubGuard = bassObj?.optBoolean("tight_sub_guard", fallback.bassEnhancement.tightSubGuard) ?: fallback.bassEnhancement.tightSubGuard
                ),
                analogWarmth = AnalogWarmthConfig(
                    enabled = warmthObj?.optBoolean("enabled", warmthAmt > 0f) ?: (warmthAmt > 0f),
                    amount = warmthAmt,
                    character = WarmthCharacter.fromKey(warmthObj?.optString("character", fallback.analogWarmth.character.key))
                ),
                harmonicGenerator = HarmonicGeneratorConfig(
                    enabled = harmObj?.optBoolean("enabled", harmAmt > 0f) ?: (harmAmt > 0f),
                    amount = harmAmt,
                    focusHz = finite(harmObj?.optDouble("focus_hz", fallback.harmonicGenerator.focusHz.toDouble()) ?: fallback.harmonicGenerator.focusHz.toDouble(), 3200.0).toFloat().coerceIn(1200f, 10000f),
                    oddEvenMix = finite(harmObj?.optDouble("odd_even_mix", fallback.harmonicGenerator.oddEvenMix.toDouble()) ?: fallback.harmonicGenerator.oddEvenMix.toDouble(), 35.0).toFloat().coerceIn(0f, 100f)
                ),
                punchControl = PunchControlConfig(
                    enabled = punchObj?.optBoolean("enabled", punchAmt > 0f) ?: (punchAmt > 0f),
                    amount = punchAmt,
                    attackMs = finite(punchObj?.optDouble("attack_ms", fallback.punchControl.attackMs.toDouble()) ?: fallback.punchControl.attackMs.toDouble(), 18.0).toFloat().coerceIn(2f, 60f),
                    releaseMs = finite(punchObj?.optDouble("release_ms", fallback.punchControl.releaseMs.toDouble()) ?: fallback.punchControl.releaseMs.toDouble(), 110.0).toFloat().coerceIn(35f, 400f),
                    mode = PunchMode.fromKey(punchObj?.optString("mode", fallback.punchControl.mode.key))
                ),
                deEsser = DeEsserConfig(
                    enabled = deObj?.optBoolean("enabled", deAmt > 0f) ?: (deAmt > 0f),
                    amount = deAmt,
                    frequencyHz = finite(deObj?.optDouble("frequency_hz", fallback.deEsser.frequencyHz.toDouble()) ?: fallback.deEsser.frequencyHz.toDouble(), 6300.0).toFloat().coerceIn(4000f, 9000f),
                    width = DeEsserWidth.fromKey(deObj?.optString("width", fallback.deEsser.width.key))
                ),
                multibandCompressor = MultibandCompressorConfig(
                    enabled = mbcObj?.optBoolean("enabled", fallback.multibandCompressor.enabled) ?: fallback.multibandCompressor.enabled,
                    lowThresholdDb = finite(mbcObj?.optDouble("low_threshold_db", fallback.multibandCompressor.lowThresholdDb.toDouble()) ?: fallback.multibandCompressor.lowThresholdDb.toDouble(), -18.0).toFloat().coerceIn(-40f, 0f),
                    lowRatio = finite(mbcObj?.optDouble("low_ratio", fallback.multibandCompressor.lowRatio.toDouble()) ?: fallback.multibandCompressor.lowRatio.toDouble(), 2.5).toFloat().coerceIn(1f, 12f),
                    midThresholdDb = finite(mbcObj?.optDouble("mid_threshold_db", fallback.multibandCompressor.midThresholdDb.toDouble()) ?: fallback.multibandCompressor.midThresholdDb.toDouble(), -18.0).toFloat().coerceIn(-40f, 0f),
                    midRatio = finite(mbcObj?.optDouble("mid_ratio", fallback.multibandCompressor.midRatio.toDouble()) ?: fallback.multibandCompressor.midRatio.toDouble(), 2.0).toFloat().coerceIn(1f, 12f),
                    highThresholdDb = finite(mbcObj?.optDouble("high_threshold_db", fallback.multibandCompressor.highThresholdDb.toDouble()) ?: fallback.multibandCompressor.highThresholdDb.toDouble(), -16.0).toFloat().coerceIn(-40f, 0f),
                    highRatio = finite(mbcObj?.optDouble("high_ratio", fallback.multibandCompressor.highRatio.toDouble()) ?: fallback.multibandCompressor.highRatio.toDouble(), 2.0).toFloat().coerceIn(1f, 12f)
                ),
                maskingConfig = FrequencyMaskingConfig(
                    enabled = maskEnabled,
                    sensitivity = finite(maskObj?.optDouble("sensitivity", fallback.maskingConfig.sensitivity.toDouble()) ?: fallback.maskingConfig.sensitivity.toDouble(), 55.0).toFloat().coerceIn(10f, 100f),
                    maxCutDb = finite(maskObj?.optDouble("max_cut_db", fallback.maskingConfig.maxCutDb.toDouble()) ?: fallback.maskingConfig.maxCutDb.toDouble(), 4.5).toFloat().coerceIn(1f, 7.5f),
                    protectVocals = maskObj?.optBoolean("protect_vocals", fallback.maskingConfig.protectVocals) ?: fallback.maskingConfig.protectVocals,
                    autoSafeClamp = maskObj?.optBoolean("auto_safe_clamp", fallback.maskingConfig.autoSafeClamp) ?: fallback.maskingConfig.autoSafeClamp
                ),
                appliedMaskingOffsetsDb = if (parsedOffsets.isNotEmpty()) parsedOffsets else fallback.appliedMaskingOffsetsDb
            )
        }
    }
}

enum class ProModulesQuickPreset(
    val label: String,
    private val bass: Float = 0f,
    private val warmth: Float = 0f,
    private val harmonic: Float = 0f,
    private val punch: Float = 0f,
    private val deEss: Float = 0f
) {
    FLAT("Bypass / Flat"),
    VOCAL_CLEAN("Vocal Clean"),
    WARM_STUDIO("Warm Studio"),
    PUNCHY_BASS("Punchy Bass"),
    BRIGHT_AIR("Bright Air"),
    KICK_DRUM("Kick Drum", bass = 52f, punch = 62f, warmth = 14f),
    BASS_INSTRUMENT("Bass", bass = 64f, punch = 42f, warmth = 22f),
    SNARE_DRUM("Snare", punch = 68f, harmonic = 24f),
    HI_HAT_CYMBAL("Hi-Hat & Cymbal", harmonic = 34f, deEss = 32f),
    GUITAR("Gitar", warmth = 24f, harmonic = 25f, punch = 18f),
    KEYBOARD_PIANO("Keyboard / Piano", warmth = 18f, harmonic = 20f, punch = 15f),
    STRING_PAD("String / Pad", warmth = 30f, harmonic = 16f, punch = 12f),
    OTHER_INSTRUMENT("Instrumen Lainnya", warmth = 15f, harmonic = 15f),
    DANGDUT_KOPLO("Dangdut Koplo", bass = 42f, warmth = 20f, harmonic = 22f, punch = 58f, deEss = 18f),
    DANGDUT_ORIGINAL("Dangdut Original", bass = 28f, warmth = 34f, harmonic = 20f, punch = 28f, deEss = 22f),
    POP_INDONESIA("Pop Indonesia", bass = 20f, warmth = 22f, harmonic = 30f, punch = 28f, deEss = 28f),
    ROCK("Rock", bass = 34f, warmth = 18f, harmonic = 28f, punch = 52f, deEss = 20f),
    SLOW_ROCK("Slow Rock", bass = 26f, warmth = 38f, harmonic = 22f, punch = 28f, deEss = 20f),
    REGGAE("Reggae", bass = 40f, warmth = 28f, harmonic = 18f, punch = 35f, deEss = 16f),
    CAMPURSARI("Campursari", bass = 24f, warmth = 32f, harmonic = 22f, punch = 28f, deEss = 22f),
    ACOUSTIC("Akustik", bass = 16f, warmth = 30f, harmonic = 22f, punch = 18f, deEss = 18f),
    DJ_REMIX("DJ Remix", bass = 54f, warmth = 18f, harmonic = 38f, punch = 56f, deEss = 24f),
    HOUSE_MUSIC("House Music", bass = 52f, warmth = 18f, harmonic = 30f, punch = 48f, deEss = 18f),
    KARAOKE_PRO("Karaoke Profesional", bass = 14f, warmth = 20f, harmonic = 25f, punch = 18f, deEss = 42f),
    LIVE_STREAM("Live Streaming BIGO / TikTok", bass = 12f, warmth = 18f, harmonic = 25f, punch = 16f, deEss = 38f);

    fun buildState(existingMasking: FrequencyMaskingConfig): ProModulesState = when (this) {
        FLAT -> ProModulesState(maskingConfig = existingMasking)
        VOCAL_CLEAN -> ProModulesState(
            bassEnhancement = BassEnhancementConfig(enabled = false, amount = 10f, focusHz = 80f, tightSubGuard = true),
            analogWarmth = AnalogWarmthConfig(enabled = true, amount = 24f, character = WarmthCharacter.TUBE),
            harmonicGenerator = HarmonicGeneratorConfig(enabled = true, amount = 22f, focusHz = 4000f, oddEvenMix = 25f),
            punchControl = PunchControlConfig(enabled = true, amount = 26f, attackMs = 14f, releaseMs = 95f, mode = PunchMode.SOFT_GLUE),
            deEsser = DeEsserConfig(enabled = true, amount = 42f, frequencyHz = 6300f, width = DeEsserWidth.NARROW),
            maskingConfig = existingMasking.copy(enabled = true, protectVocals = true)
        )
        WARM_STUDIO -> ProModulesState(
            bassEnhancement = BassEnhancementConfig(enabled = true, amount = 28f, focusHz = 63f, tightSubGuard = true),
            analogWarmth = AnalogWarmthConfig(enabled = true, amount = 48f, character = WarmthCharacter.TAPE),
            harmonicGenerator = HarmonicGeneratorConfig(enabled = true, amount = 18f, focusHz = 2800f, oddEvenMix = 20f),
            punchControl = PunchControlConfig(enabled = true, amount = 30f, attackMs = 24f, releaseMs = 145f, mode = PunchMode.SOFT_GLUE),
            deEsser = DeEsserConfig(enabled = true, amount = 25f, frequencyHz = 6300f, width = DeEsserWidth.WIDE),
            maskingConfig = existingMasking.copy(enabled = true)
        )
        PUNCHY_BASS -> ProModulesState(
            bassEnhancement = BassEnhancementConfig(enabled = true, amount = 58f, focusHz = 56f, tightSubGuard = true),
            analogWarmth = AnalogWarmthConfig(enabled = true, amount = 30f, character = WarmthCharacter.TRANSFORMER),
            harmonicGenerator = HarmonicGeneratorConfig(enabled = true, amount = 20f, focusHz = 2500f, oddEvenMix = 45f),
            punchControl = PunchControlConfig(enabled = true, amount = 52f, attackMs = 20f, releaseMs = 90f, mode = PunchMode.DRUM_SNAP),
            deEsser = DeEsserConfig(enabled = true, amount = 18f, frequencyHz = 7000f, width = DeEsserWidth.NARROW),
            maskingConfig = existingMasking.copy(enabled = true)
        )
        BRIGHT_AIR -> ProModulesState(
            bassEnhancement = BassEnhancementConfig(enabled = true, amount = 18f, focusHz = 63f, tightSubGuard = true),
            analogWarmth = AnalogWarmthConfig(enabled = true, amount = 16f, character = WarmthCharacter.TAPE),
            harmonicGenerator = HarmonicGeneratorConfig(enabled = true, amount = 46f, focusHz = 6300f, oddEvenMix = 38f),
            punchControl = PunchControlConfig(enabled = true, amount = 34f, attackMs = 12f, releaseMs = 85f, mode = PunchMode.TIGHT_PUNCH),
            deEsser = DeEsserConfig(enabled = true, amount = 48f, frequencyHz = 6300f, width = DeEsserWidth.NARROW),
            maskingConfig = existingMasking.copy(enabled = true)
        )
        else -> ProModulesState(
            bassEnhancement = BassEnhancementConfig(enabled = bass > 0f, amount = bass, focusHz = if (this == KICK_DRUM) 72f else 58f),
            analogWarmth = AnalogWarmthConfig(enabled = warmth > 0f, amount = warmth, character = WarmthCharacter.TAPE),
            harmonicGenerator = HarmonicGeneratorConfig(enabled = harmonic > 0f, amount = harmonic, focusHz = 3600f, oddEvenMix = 30f),
            punchControl = PunchControlConfig(enabled = punch > 0f, amount = punch, mode = PunchMode.DRUM_SNAP),
            deEsser = DeEsserConfig(enabled = deEss > 0f, amount = deEss, frequencyHz = 6400f),
            maskingConfig = existingMasking.copy(enabled = true, protectVocals = this == KARAOKE_PRO || this == LIVE_STREAM)
        )
    }
}

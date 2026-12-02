package com.rr.proeq.preset

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import com.rr.proeq.model.CompressorState
import com.rr.proeq.model.EqBandState
import com.rr.proeq.model.FilterType
import com.rr.proeq.model.Iso31Bands
import com.rr.proeq.model.MasterKnobsState
import com.rr.proeq.model.PresetCategory
import com.rr.proeq.model.Rotation360State
import com.rr.proeq.model.RotationDirection
import com.rr.proeq.model.RrProEqPreset

object GeminiPresetParser {

    private val prettyGson: Gson = GsonBuilder().setPrettyPrinting().create()

    fun buildGeminiPromptTemplate(userGoal: String): String {
        val goalText = userGoal.ifBlank {
            "musik pop/akustik dengan vokal jernih, bass dalam namun bulat, dan panggung 360 derajat luas"
        }
        return """
Buatkan preset audio profesional untuk aplikasi Android "Rr Pro EQ" (31-Band Pro EQ + Studio Compressor + 4 Master Knobs + Auto 360° 3D Audio Rotation) dengan karakter suara: "$goalText".

WAJIB keluarkan HANYA JSON valid tanpa penjelasan tambahan dengan struktur persis seperti berikut:
{
  "preset_name": "Nama Preset Singkat",
  "eq_bands": [
    {"band": 1, "freq": 20, "gain": 0.0, "q": 1.41, "type": "LOW_SHELF", "enabled": true}
  ],
  "compressor": {
    "enabled": true,
    "threshold": -18.0,
    "ratio": 3.0,
    "attack": 15.0,
    "release": 120.0,
    "knee": 6.0,
    "makeup": 2.0,
    "auto_makeup": false
  },
  "knobs": {
    "clarity": 40,
    "virtualizer": 30,
    "limiter_ceiling": -0.3,
    "limiter_drive": 1.0,
    "surround": 20
  },
  "rotation_360": {
    "enabled": false,
    "speed_hz": 0.25,
    "direction": "CLOCKWISE",
    "depth": 75,
    "surround_width": 65
  }
}

Aturan parameter:
- "eq_bands" berisi hingga 31 objek (band 1..31 untuk frekuensi ISO: 20, 25, 31.5, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800, 1000, 1250, 1600, 2000, 2500, 3150, 4000, 5000, 6300, 8000, 10000, 12500, 16000, 20000). Band yang flat 0 dB boleh dihilangkan atau diisi 0.0.
- "gain": -24.0 sampai 24.0 (dB)
- "q": 0.1 sampai 10.0
- "type": salah satu dari "BELL", "LOW_SHELF", "HIGH_SHELF", "LOW_CUT", "HIGH_CUT"
- "compressor": threshold (-60..0), ratio (1..20), attack (0.1..200 ms), release (10..1000 ms), knee (0..24 dB), makeup (0..24 dB)
- "knobs": clarity (0..100), virtualizer (0..100), limiter_ceiling (-12..0 dB), limiter_drive (0..12 dB), surround (0..100)
- "rotation_360": enabled (true/false), speed_hz (0.05..2.0), direction ("CLOCKWISE", "COUNTER_CLOCKWISE", "PING_PONG"), depth (0..100), surround_width (0..100)
        """.trimIndent()
    }

    fun parseFromGeminiResponse(rawInput: String): Result<RrProEqPreset> {
        return try {
            val cleanedJson = extractJsonObject(rawInput)
                ?: return Result.failure(IllegalArgumentException("Format JSON tidak ditemukan. Pastikan Anda menyalin seluruh blok JSON dari Gemini AI."))

            val root = JsonParser.parseString(cleanedJson).asJsonObject
            val presetName = root.get("preset_name")?.asString?.takeIf { it.isNotBlank() }
                ?: root.get("name")?.asString?.takeIf { it.isNotBlank() }
                ?: "Gemini AI Studio Preset"

            val defaultBands = Iso31Bands.createDefaultBands().toMutableList()
            val eqArray = root.getAsJsonArray("eq_bands") ?: root.getAsJsonArray("bands")

            if (eqArray != null) {
                for (element in eqArray) {
                    if (!element.isJsonObject) continue
                    val obj = element.asJsonObject
                    val bandNum = obj.get("band")?.asInt
                    val idx = when {
                        bandNum != null && bandNum in 1..31 -> bandNum - 1
                        obj.has("index") -> obj.get("index").asInt.coerceIn(0, 30)
                        obj.has("freq") -> findNearestBandIndex(obj.get("freq").asFloat)
                        else -> continue
                    }

                    val base = defaultBands[idx]
                    val freq = obj.get("freq")?.asFloat?.coerceIn(20f, 20000f) ?: base.frequency
                    val gain = (obj.get("gain")?.asFloat ?: obj.get("gainDb")?.asFloat ?: base.gainDb)
                        .coerceIn(-24f, 24f)
                    val q = (obj.get("q")?.asFloat ?: obj.get("qFactor")?.asFloat ?: base.qFactor)
                        .coerceIn(0.1f, 10f)
                    val typeStr = (obj.get("type")?.asString ?: obj.get("filterType")?.asString ?: base.filterType.name)
                        .uppercase().replace("-", "_").replace(" ", "_")
                    val filterType = runCatching { FilterType.valueOf(typeStr) }.getOrDefault(base.filterType)
                    val enabled = obj.get("enabled")?.asBoolean ?: true

                    defaultBands[idx] = EqBandState(
                        index = idx,
                        frequency = freq,
                        gainDb = gain,
                        qFactor = q,
                        filterType = filterType,
                        enabled = enabled
                    )
                }
            }

            val compObj = root.getAsJsonObject("compressor")
            val compressor = if (compObj != null) {
                CompressorState(
                    enabled = compObj.get("enabled")?.asBoolean ?: true,
                    thresholdDb = (compObj.get("threshold")?.asFloat ?: compObj.get("thresholdDb")?.asFloat ?: -18f)
                        .coerceIn(-60f, 0f),
                    ratio = (compObj.get("ratio")?.asFloat ?: 3.0f).coerceIn(1f, 20f),
                    attackMs = (compObj.get("attack")?.asFloat ?: compObj.get("attackMs")?.asFloat ?: 15f)
                        .coerceIn(0.1f, 200f),
                    releaseMs = (compObj.get("release")?.asFloat ?: compObj.get("releaseMs")?.asFloat ?: 120f)
                        .coerceIn(10f, 1000f),
                    kneeDb = (compObj.get("knee")?.asFloat ?: compObj.get("kneeDb")?.asFloat ?: 6f)
                        .coerceIn(0f, 24f),
                    makeupGainDb = (compObj.get("makeup")?.asFloat ?: compObj.get("makeupGainDb")?.asFloat ?: 0f)
                        .coerceIn(0f, 24f),
                    autoMakeup = compObj.get("auto_makeup")?.asBoolean ?: compObj.get("autoMakeup")?.asBoolean ?: false
                )
            } else {
                CompressorState()
            }

            val knobsObj = root.getAsJsonObject("knobs")
            val knobs = if (knobsObj != null) {
                MasterKnobsState(
                    clarity = (knobsObj.get("clarity")?.asFloat ?: 0f).coerceIn(0f, 100f),
                    virtualizer = (knobsObj.get("virtualizer")?.asFloat ?: 0f).coerceIn(0f, 100f),
                    limiterCeilingDb = (knobsObj.get("limiter_ceiling")?.asFloat
                        ?: knobsObj.get("limiterCeilingDb")?.asFloat
                        ?: knobsObj.get("limiter")?.asFloat
                        ?: -0.3f).coerceIn(-12f, 0f),
                    limiterDriveDb = (knobsObj.get("limiter_drive")?.asFloat
                        ?: knobsObj.get("limiterDriveDb")?.asFloat
                        ?: 0f).coerceIn(0f, 12f),
                    surround = (knobsObj.get("surround")?.asFloat ?: 0f).coerceIn(0f, 100f)
                )
            } else {
                MasterKnobsState()
            }

            val rotObj = root.getAsJsonObject("rotation_360") ?: root.getAsJsonObject("rotation360")
            val rotation360 = if (rotObj != null) {
                val dirRaw = (rotObj.get("direction")?.asString ?: "CLOCKWISE")
                    .uppercase().replace("-", "_").replace(" ", "_")
                val dir = runCatching { RotationDirection.valueOf(dirRaw) }
                    .getOrDefault(RotationDirection.CLOCKWISE)
                Rotation360State(
                    enabled = rotObj.get("enabled")?.asBoolean ?: false,
                    speedHz = (rotObj.get("speed_hz")?.asFloat ?: rotObj.get("speedHz")?.asFloat ?: 0.25f)
                        .coerceIn(0.05f, 2.0f),
                    direction = dir,
                    depthPercent = (rotObj.get("depth")?.asFloat ?: rotObj.get("depthPercent")?.asFloat ?: 75f)
                        .coerceIn(0f, 100f),
                    surroundWidthPercent = (rotObj.get("surround_width")?.asFloat
                        ?: rotObj.get("surroundWidthPercent")?.asFloat
                        ?: 65f).coerceIn(0f, 100f)
                )
            } else {
                Rotation360State()
            }

            Result.success(
                RrProEqPreset(
                    name = presetName.trim(),
                    category = PresetCategory.GEMINI_AI,
                    bands = defaultBands,
                    compressor = compressor,
                    knobs = knobs,
                    rotation360 = rotation360
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Gagal membaca JSON preset: ${e.localizedMessage}"))
        }
    }

    fun exportPresetToJson(preset: RrProEqPreset): String {
        val exportMap = linkedMapOf(
            "preset_name" to preset.name,
            "eq_bands" to preset.bands.map { band ->
                linkedMapOf(
                    "band" to (band.index + 1),
                    "freq" to band.frequency,
                    "gain" to band.gainDb,
                    "q" to band.qFactor,
                    "type" to band.filterType.name,
                    "enabled" to band.enabled
                )
            },
            "compressor" to linkedMapOf(
                "enabled" to preset.compressor.enabled,
                "threshold" to preset.compressor.thresholdDb,
                "ratio" to preset.compressor.ratio,
                "attack" to preset.compressor.attackMs,
                "release" to preset.compressor.releaseMs,
                "knee" to preset.compressor.kneeDb,
                "makeup" to preset.compressor.makeupGainDb,
                "auto_makeup" to preset.compressor.autoMakeup
            ),
            "knobs" to linkedMapOf(
                "clarity" to preset.knobs.clarity,
                "virtualizer" to preset.knobs.virtualizer,
                "limiter_ceiling" to preset.knobs.limiterCeilingDb,
                "limiter_drive" to preset.knobs.limiterDriveDb,
                "surround" to preset.knobs.surround
            ),
            "rotation_360" to linkedMapOf(
                "enabled" to preset.rotation360.enabled,
                "speed_hz" to preset.rotation360.speedHz,
                "direction" to preset.rotation360.direction.name,
                "depth" to preset.rotation360.depthPercent,
                "surround_width" to preset.rotation360.surroundWidthPercent
            )
        )
        return prettyGson.toJson(exportMap)
    }

    private fun extractJsonObject(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start == -1 || end == -1 || end <= start) return null
        return raw.substring(start, end + 1)
    }

    private fun findNearestBandIndex(freq: Float): Int {
        var bestIdx = 0
        var bestDiff = Float.MAX_VALUE
        Iso31Bands.FREQUENCIES.forEachIndexed { index, isoFreq ->
            val diff = kotlin.math.abs(isoFreq - freq)
            if (diff < bestDiff) {
                bestDiff = diff
                bestIdx = index
            }
        }
        return bestIdx
    }
}

package com.rr.proeq.assistant

import com.rr.proeq.model.CompressorState
import com.rr.proeq.model.MasterKnobsState
import com.rr.proeq.model.RrProEqPreset
import com.rr.proeq.modules.BassEnhancementConfig
import com.rr.proeq.modules.ProModulesState
import org.json.JSONArray
import org.json.JSONObject

data class AiDspChangeSet(
    val reply: String,
    val eqDeltaDb: List<Float>,
    val compressorThresholdDb: Float? = null,
    val compressorRatio: Float? = null,
    val compressorAttackMs: Float? = null,
    val compressorReleaseMs: Float? = null,
    val bassEnhancementAmount: Float? = null,
    val limiterCeilingDb: Float? = null
)

object AiDspParameterEngine {
    fun parseAndApply(rawJson: String, current: RrProEqPreset): MusicAssistantProposal {
        val json = JSONObject(rawJson)
        val changes = AiDspChangeSet(
            reply = json.optString("reply", "Perubahan DSP telah disiapkan."),
            eqDeltaDb = json.optJSONArray("eq_delta_db").toFloatList(),
            compressorThresholdDb = json.optionalFloat("compressor_threshold_db"),
            compressorRatio = json.optionalFloat("compressor_ratio"),
            compressorAttackMs = json.optionalFloat("compressor_attack_ms"),
            compressorReleaseMs = json.optionalFloat("compressor_release_ms"),
            bassEnhancementAmount = json.optionalFloat("bass_enhancement_amount"),
            limiterCeilingDb = json.optionalFloat("limiter_ceiling_db")
        )
        return MusicAssistantProposal(
            reply = changes.reply,
            preset = apply(changes, current),
            spectrumSummary = "Koreksi dihitung oleh AI online dari analisis audio terukur yang dikirim aplikasi."
        )
    }

    fun apply(changes: AiDspChangeSet, current: RrProEqPreset): RrProEqPreset {
        val deltas = changes.eqDeltaDb
        val nextBands = current.bands.map { band ->
            val delta = deltas.getOrNull(band.index)?.takeIf { it.isFinite() }?.coerceIn(-3f, 3f) ?: 0f
            band.copy(gainDb = (band.gainDb + delta).coerceIn(-12f, 12f))
        }
        val compressor = current.compressor.copy(
            enabled = true,
            thresholdDb = changes.compressorThresholdDb?.takeIf { it.isFinite() }?.coerceIn(-48f, -3f)
                ?: current.compressor.thresholdDb,
            ratio = changes.compressorRatio?.takeIf { it.isFinite() }?.coerceIn(1f, 12f)
                ?: current.compressor.ratio,
            attackMs = changes.compressorAttackMs?.takeIf { it.isFinite() }?.coerceIn(2f, 100f)
                ?: current.compressor.attackMs,
            releaseMs = changes.compressorReleaseMs?.takeIf { it.isFinite() }?.coerceIn(20f, 500f)
                ?: current.compressor.releaseMs
        )
        val knobs = current.knobs.copy(
            limiterCeilingDb = changes.limiterCeilingDb?.takeIf { it.isFinite() }?.coerceIn(-6f, -0.1f)
                ?: current.knobs.limiterCeilingDb
        )
        val oldModules = runCatching {
            ProModulesState.fromJson(current.proModulesJson ?: "{}")
        }.getOrDefault(ProModulesState())
        val bassAmount = changes.bassEnhancementAmount?.takeIf { it.isFinite() }?.coerceIn(0f, 100f)
        val nextModules = if (bassAmount != null) {
            oldModules.copy(
                bassEnhancement = oldModules.bassEnhancement.copy(
                    enabled = bassAmount > 0f,
                    amount = bassAmount
                )
            )
        } else oldModules
        return current.copy(
            id = 0L,
            name = "AI Music Assistant",
            bands = nextBands,
            compressor = compressor,
            knobs = knobs,
            proModulesJson = nextModules.toJson()
        )
    }

    private fun JSONObject.optionalFloat(key: String): Float? =
        if (has(key) && !isNull(key)) optDouble(key).toFloat() else null

    private fun JSONArray?.toFloatList(): List<Float> {
        if (this == null) return emptyList()
        return (0 until length()).map { getDouble(it).toFloat() }
    }
}

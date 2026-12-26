package com.rr.proeq.assistant

import com.rr.proeq.model.CompressorState
import com.rr.proeq.model.RrProEqPreset
import kotlin.math.max

data class MusicAssistantProposal(
    val reply: String,
    val preset: RrProEqPreset,
    val spectrumSummary: String
)

/**
 * Local, deterministic DSP assistant. It uses the live spectrum and natural-language
 * intent keywords so it remains usable without an API key or audio upload.
 */
object AiMusicAssistantEngine {
    fun propose(
        command: String,
        current: RrProEqPreset,
        spectrum: List<Float>,
        peakDbfs: Float = -100f,
        rmsDbfs: Float = -100f,
        spectralCentroidHz: Float = 0f
    ): MusicAssistantProposal {
        val text = command.trim().lowercase()
        val low = average(spectrum, 0, 7)
        val mid = average(spectrum, 8, 20)
        val high = average(spectrum, 21, 30)
        val imbalance = (maxOf(low, mid, high) - minOf(low, mid, high)).coerceIn(0f, 1f)
        val summary = if (spectrum.any { it > 0.01f }) {
            "LOW ${(low * 100f).toInt()}%, MID ${(mid * 100f).toInt()}%, HIGH ${(high * 100f).toInt()}%; peak ${peakDbfs.toInt()} dBFS, RMS ${rmsDbfs.toInt()} dBFS, centroid ${spectralCentroidHz.toInt()} Hz."
        } else {
            "Belum ada sinyal terukur. Putar audio dari sesi yang didukung Android untuk analisis spektrum."
        }

        val gains = current.bands.associate { it.index to it.gainDb }.toMutableMap()
        var compressor = current.compressor
        var knobs = current.knobs
        val replies = mutableListOf<String>()
        fun add(indices: IntRange, amount: Float) {
            indices.forEach { i -> gains[i] = ((gains[i] ?: 0f) + amount).coerceIn(-12f, 12f) }
        }

        val bassMentioned = text.containsAny("bass", "sub", "kick", "low", "nendang")
        val vocalMentioned = text.containsAny("vokal", "vocal", "voice", "karaoke", "suara")
        val highMentioned = text.containsAny("treble", "high", "tajam", "sibilan", "nyaring", "air", "detail")
        val warmMentioned = text.containsAny("hangat", "warm", "lembut", "soft")
        val balanceRequested = text.containsAny("balance", "seimbang", "otomatis", "auto", "analisis", "koreksi")
        val tooMuchBass = text.containsAny("bass berlebih", "bass kebesaran", "bass terlalu", "bass boomy", "bass muddy")
        val weakBass = text.containsAny("bass kurang", "bass kecil", "bass tipis", "bass lemah", "more bass", "boost bass")
        val sharpHigh = highMentioned && text.containsAny("terlalu", "tajam", "berlebih", "keras", "sibilan")
        val weakHigh = highMentioned && text.containsAny("kurang", "tipis", "redup", "tambah", "boost")

        if (bassMentioned || balanceRequested) {
            val observed = (mid - low).coerceIn(-0.35f, 0.35f)
            val correction = (0.8f + observed * 3.0f + if (weakBass) 0.8f else 0f).coerceIn(0.5f, 2.4f)
            add(2..7, if (tooMuchBass) -correction else correction)
            if (tooMuchBass || low > mid + 0.06f) add(10..13, -0.8f)
            else add(10..13, -0.3f)
            replies += if (tooMuchBass) "Bass diturunkan berdasarkan energi low yang terukur." else "Bass disesuaikan berdasarkan energi low dibanding mid."
        }
        if (highMentioned || balanceRequested) {
            val observed = (high - mid).coerceIn(-0.35f, 0.35f)
            val correction = (0.7f + observed * 3.0f + if (weakHigh) 0.8f else 0f).coerceIn(0.5f, 2.2f)
            add(23..29, if (sharpHigh) -correction else correction)
            replies += if (sharpHigh) "Treble dikurangi karena Anda menyebutnya tajam; besarnya koreksi ikut energi high yang dianalisis." else "Treble disesuaikan dengan keseimbangan high terhadap mid."
        }
        if (vocalMentioned) {
            val presence = (1.5f + (mid - average(spectrum, 17, 22)) * 2f).coerceIn(0.8f, 2.5f)
            add(17..22, presence)
            add(10..13, -0.5f)
            compressor = compressor.copy(enabled = true, thresholdDb = -22f, ratio = 2.6f, attackMs = 12f)
            replies += "Presence vokal dan kompresi halus disesuaikan dari kurva aktual."
        }
        if (warmMentioned) {
            add(5..10, (0.7f + (mid - low).coerceAtLeast(0f)).coerceIn(0.5f, 1.5f))
            add(24..29, -0.8f)
            replies += "Karakter dibuat hangat dengan koreksi kecil pada low-mid dan high."
        }
        if (text.containsAny("kompres", "compress", "dinamis", "dinamika") || (peakDbfs > -1.0f && rmsDbfs > -24f)) {
            compressor = compressor.copy(enabled = true, thresholdDb = if (peakDbfs > -1f) -20f else -22f, ratio = 2.8f, attackMs = 15f, releaseMs = 125f)
            replies += "Kompresi mempertimbangkan peak dan RMS yang sedang terukur."
        }
        if (peakDbfs > -1.0f) {
            knobs = knobs.copy(limiterCeilingDb = minOf(knobs.limiterCeilingDb, -1.0f))
            replies += "Peak mendekati 0 dBFS; ceiling limiter diturunkan untuk memberi headroom."
        }
        if (balanceRequested && !bassMentioned && !highMentioned) {
            val correction = (imbalance * 8f).coerceIn(0.5f, 2f)
            when {
                low > mid && low > high -> add(2..7, -correction)
                high > mid && high > low -> add(23..29, -correction)
                else -> { add(10..14, -correction * 0.5f); add(18..21, correction * 0.4f) }
            }
            replies += "Kurva keseluruhan diseimbangkan menurut perbedaan energi LOW/MID/HIGH."
        }

        if (replies.isEmpty()) {
            replies += "Saya belum bisa memetakan perintah ini dengan cukup yakin. Uraikan hasil yang diinginkan, misalnya bass kurang besar dan treble terlalu tajam."
        }
        val proposed = current.copy(
            id = 0L,
            name = "AI Music Assistant",
            bands = current.bands.map { band -> band.copy(gainDb = gains[band.index] ?: band.gainDb) },
            compressor = compressor,
            knobs = knobs
        )
        return MusicAssistantProposal(replies.joinToString(" "), proposed, summary)
    }

    private fun average(values: List<Float>, from: Int, to: Int): Float {
        if (values.isEmpty()) return 0f
        val end = to.coerceAtMost(values.lastIndex)
        if (from > end) return 0f
        return (from..end).map { values[it] }.average().toFloat()
    }

    private fun String.containsAny(vararg terms: String): Boolean = terms.any { contains(it) }
}

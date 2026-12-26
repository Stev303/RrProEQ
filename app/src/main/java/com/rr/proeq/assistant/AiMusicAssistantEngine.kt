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
        spectrum: List<Float>
    ): MusicAssistantProposal {
        val text = command.trim().lowercase()
        val low = average(spectrum, 0, 7)
        val mid = average(spectrum, 8, 20)
        val high = average(spectrum, 21, 30)
        val summary = when {
            spectrum.isEmpty() -> "Menunggu data spektrum dari audio yang sedang diputar."
            low > mid + 0.08f -> "Energi bass terukur lebih dominan daripada mid."
            high > mid + 0.08f -> "Energi treble terukur lebih dominan daripada mid."
            mid > low + 0.08f && mid > high + 0.08f -> "Energi mid terukur cukup dominan."
            else -> "Spektrum aktif relatif seimbang pada low, mid, dan high."
        }

        val gains = current.bands.associate { it.index to it.gainDb }.toMutableMap()
        var compressor = current.compressor
        var reply = "Saya membaca spektrum audio aktif dan membuat koreksi kecil yang bisa Anda dengarkan dulu."

        fun add(indices: IntRange, amount: Float) {
            indices.forEach { i -> gains[i] = ((gains[i] ?: 0f) + amount).coerceIn(-12f, 12f) }
        }

        when {
            text.containsAny("bass", "sub", "kick", "low", "nendang") -> {
                add(2..6, 2.2f)
                add(10..13, -1.0f)
                compressor = compressor.copy(enabled = true, thresholdDb = -20f, ratio = 3.0f)
                reply = "Bass saya perkuat sedikit, low-mid saya rapikan, lalu kompresor dibuat lebih terkendali."
            }
            text.containsAny("vokal", "vocal", "voice", "karaoke", "suara") -> {
                add(17..22, 2.0f)
                add(10..13, -0.8f)
                compressor = compressor.copy(enabled = true, thresholdDb = -22f, ratio = 2.6f, attackMs = 12f)
                reply = "Kejelasan vokal saya naikkan pada area presence dan kompresi dibuat lebih halus."
            }
            text.containsAny("terang", "bright", "treble", "air", "detail") -> {
                add(22..27, 1.5f)
                reply = "Detail high saya angkat tipis. Jika terdengar tajam, minta saya kurangi treble."
            }
            text.containsAny("hangat", "warm", "lembut", "soft") -> {
                add(5..10, 1.0f)
                add(24..29, -1.0f)
                reply = "Karakter dibuat lebih hangat dengan high yang sedikit dilembutkan."
            }
            text.containsAny("balance", "seimbang", "otomatis", "auto", "analisis", "koreksi") -> {
                val spread = max(max(low, mid), high) - minOf(low, mid, high)
                val correction = (spread * 10f).coerceIn(0.5f, 2.5f)
                when {
                    low > mid && low > high -> { add(2..7, -correction); add(17..20, correction * 0.55f) }
                    high > low && high > mid -> { add(23..29, -correction); add(16..20, correction * 0.55f) }
                    else -> { add(10..14, -correction * 0.55f); add(3..6, correction * 0.35f); add(25..28, correction * 0.35f) }
                }
                reply = "Saya menyeimbangkan kurva berdasarkan energi low, mid, dan high yang sedang terukur."
            }
            text.containsAny("kompres", "compress", "dinamis", "dinamika") -> {
                compressor = compressor.copy(enabled = true, thresholdDb = -20f, ratio = 3.2f, attackMs = 15f, releaseMs = 125f)
                reply = "Kompresor saya aktifkan dengan rasio sedang untuk merapikan dinamika."
            }
            else -> {
                val correction = (max(max(low, mid), high) - minOf(low, mid, high)).coerceIn(0f, 1f) * 10f
                add(2..7, if (low > high) -correction else correction)
                add(23..29, if (high > low) -correction else correction)
                reply = "Perintah belum spesifik, jadi saya membuat koreksi spektrum ringan. Coba: bass lebih tegas, vokal lebih jelas, lebih hangat, atau seimbangkan."
            }
        }

        val nextBands = current.bands.map { band -> band.copy(gainDb = gains[band.index] ?: band.gainDb) }
        val proposed = current.copy(
            id = 0L,
            name = "AI Music Assistant",
            bands = nextBands,
            compressor = compressor
        )
        return MusicAssistantProposal(reply, proposed, summary)
    }

    private fun average(values: List<Float>, from: Int, to: Int): Float {
        if (values.isEmpty()) return 0f
        val end = to.coerceAtMost(values.lastIndex)
        if (from > end) return 0f
        return (from..end).map { values[it] }.average().toFloat()
    }

    private fun String.containsAny(vararg terms: String): Boolean = terms.any { contains(it) }
}

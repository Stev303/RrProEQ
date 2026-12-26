package com.rr.proeq.audio

import android.media.audiofx.Visualizer
import android.util.Log
import com.rr.proeq.model.Iso31Bands
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sqrt

data class AudioAnalysisFrame(
    val bands31: FloatArray,
    val outputLevel: Float,
    val peakDbfs: Float,
    val rmsDbfs: Float,
    val spectralCentroidHz: Float
)

class SpectrumAnalyzerManager(
    private val onSpectrumUpdated: (AudioAnalysisFrame) -> Unit
) {
    companion object {
        private const val TAG = "RrSpectrumAnalyzer"
    }

    private var visualizer: Visualizer? = null
    private val smoothedBands = FloatArray(31) { 0f }

    @Volatile private var latestPeak = 0f
    @Volatile private var latestRms = 0f

    fun start(audioSessionId: Int = 0) {
        stop()
        try {
            val captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
            visualizer = Visualizer(audioSessionId).apply {
                this.captureSize = captureSize
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, samplingRate: Int) {
                            waveform?.let(::processWaveform)
                        }

                        override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                            if (fft == null || fft.size < 4) return
                            processFftData(fft, samplingRate / 1000f)
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    true,
                    true
                )
                enabled = true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Visualizer tidak aktif: ${e.message}")
        }
    }

    private fun processWaveform(waveform: ByteArray) {
        if (waveform.isEmpty()) return
        var sumSquares = 0.0
        var peak = 0f
        waveform.forEach { sample ->
            val value = ((sample.toInt() and 0xff) - 128) / 128f
            peak = maxOf(peak, kotlin.math.abs(value))
            sumSquares += value.toDouble() * value
        }
        latestPeak = peak.coerceIn(0f, 1f)
        latestRms = sqrt(sumSquares / waveform.size).toFloat().coerceIn(0f, 1f)
    }

    private fun processFftData(fft: ByteArray, sampleRateHz: Float) {
        val n = fft.size / 2
        if (n <= 1) return
        val nyquist = (sampleRateHz.takeIf { it > 0f } ?: 48000f) / 2f
        var magnitudeSum = 0f
        var weightedFrequency = 0f
        val targetFreqs = Iso31Bands.FREQUENCIES

        for (i in 0 until 31) {
            val freq = targetFreqs[i]
            val binIndex = ((freq / nyquist) * (n - 1)).toInt().coerceIn(1, n - 1)
            val re = fft[binIndex * 2].toFloat()
            val im = fft[binIndex * 2 + 1].toFloat()
            val magnitude = hypot(re, im)
            val normalized = if (magnitude > 0.5f) {
                (ln(magnitude.toDouble() + 1.0) / ln(128.0)).toFloat().coerceIn(0f, 1f)
            } else 0f

            val current = smoothedBands[i]
            smoothedBands[i] = if (normalized > current) current * 0.35f + normalized * 0.65f
            else current * 0.82f + normalized * 0.18f
            magnitudeSum += magnitude
            weightedFrequency += freq * magnitude
        }

        val overallLevel = ((smoothedBands.sum() / 31f) * 1.45f).coerceIn(0f, 1f)
        val centroid = if (magnitudeSum > 0f) weightedFrequency / magnitudeSum else 0f
        onSpectrumUpdated(
            AudioAnalysisFrame(
                bands31 = smoothedBands.copyOf(),
                outputLevel = overallLevel,
                peakDbfs = amplitudeToDbfs(latestPeak),
                rmsDbfs = amplitudeToDbfs(latestRms),
                spectralCentroidHz = centroid
            )
        )
    }

    private fun amplitudeToDbfs(amplitude: Float): Float =
        (20f * kotlin.math.log10(amplitude.coerceAtLeast(0.00001f))).coerceIn(-100f, 0f)

    fun stop() {
        try {
            visualizer?.enabled = false
            visualizer?.release()
        } catch (_: Exception) {
        } finally {
            visualizer = null
        }
    }
}

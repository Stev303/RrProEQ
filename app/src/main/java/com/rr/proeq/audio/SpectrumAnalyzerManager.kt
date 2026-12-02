package com.rr.proeq.audio

import android.media.audiofx.Visualizer
import android.util.Log
import com.rr.proeq.model.Iso31Bands
import kotlin.math.hypot
import kotlin.math.ln

class SpectrumAnalyzerManager(
    private val onSpectrumUpdated: (bands31: FloatArray, outputLevel: Float) -> Unit
) {
    companion object {
        private const val TAG = "RrSpectrumAnalyzer"
    }

    private var visualizer: Visualizer? = null
    private val smoothedBands = FloatArray(31) { 0f }

    fun start(audioSessionId: Int = 0) {
        stop()
        try {
            val captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
            visualizer = Visualizer(audioSessionId).apply {
                this.captureSize = captureSize
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            v: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) {}

                        override fun onFftDataCapture(
                            v: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (fft == null || fft.size < 4) return
                            processFftData(fft, samplingRate / 1000f)
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    false,
                    true
                )
                enabled = true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Visualizer tidak aktif: ${e.message}")
        }
    }

    private fun processFftData(fft: ByteArray, sampleRateHz: Float) {
        val n = fft.size / 2
        if (n <= 1) return
        val nyquist = (sampleRateHz.takeIf { it > 0f } ?: 48000f) / 2f

        var sumMag = 0f
        val targetFreqs = Iso31Bands.FREQUENCIES

        for (i in 0 until 31) {
            val freq = targetFreqs[i]
            val binIndex = ((freq / nyquist) * (n - 1)).toInt().coerceIn(1, n - 1)
            val re = fft[binIndex * 2].toFloat()
            val im = fft[binIndex * 2 + 1].toFloat()
            val magnitude = hypot(re, im)

            val normalized = if (magnitude > 0.5f) {
                (ln(magnitude.toDouble() + 1.0) / ln(128.0)).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }

            val current = smoothedBands[i]
            smoothedBands[i] = if (normalized > current) {
                current * 0.35f + normalized * 0.65f
            } else {
                current * 0.82f + normalized * 0.18f
            }
            sumMag += smoothedBands[i]
        }

        val overallLevel = ((sumMag / 31f) * 1.45f).coerceIn(0f, 1f)
        onSpectrumUpdated(smoothedBands.copyOf(), overallLevel)
    }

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

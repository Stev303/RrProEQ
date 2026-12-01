package com.rr.proeq.audio

import android.media.audiofx.EnvironmentalReverb
import android.media.audiofx.Virtualizer
import android.util.Log

class SpatialEffectsManager {

    companion object {
        private const val TAG = "RrSpatialEffects"
    }

    private var virtualizer: Virtualizer? = null
    private var surroundReverb: EnvironmentalReverb? = null

    private var isEngineEnabled: Boolean = true
    private var masterVirtualizer: Float = 0f
    private var masterSurround: Float = 0f

    private var is360Active: Boolean = false
    private var width360: Float = 0f
    private var rearBoost: Float = 0f

    fun attachToSession(audioSessionId: Int) {
        release()
        try {
            virtualizer = Virtualizer(0, audioSessionId)
        } catch (e: Exception) {
            Log.w(TAG, "Virtualizer tidak didukung perangkat ini: ${e.message}")
        }

        try {
            surroundReverb = EnvironmentalReverb(0, audioSessionId).apply {
                roomLevel = -1000
                roomHFLevel = -400
                decayTime = 650
                decayHFRatio = 600
                reflectionsLevel = -800
                reflectionsDelay = 18
                reverbLevel = -1200
                reverbDelay = 25
                diffusion = 850
                density = 850
            }
        } catch (e: Exception) {
            Log.w(TAG, "EnvironmentalReverb tidak didukung sesi ini: ${e.message}")
        }
        syncEffects()
    }

    fun setEngineEnabled(enabled: Boolean) {
        isEngineEnabled = enabled
        syncEffects()
    }

    fun applyVirtualizer(percent: Float) {
        masterVirtualizer = percent.coerceIn(0f, 100f)
        syncEffects()
    }

    fun applySurround(percent: Float) {
        masterSurround = percent.coerceIn(0f, 100f)
        syncEffects()
    }

    fun update360SpatialStage(active: Boolean, surroundWidthPercent: Float, rearProximity: Float = 0f) {
        is360Active = active
        width360 = surroundWidthPercent.coerceIn(0f, 100f)
        rearBoost = if (active) (rearProximity.coerceIn(0f, 1f) * 14f) else 0f
        syncEffects()
    }

    private fun syncEffects() {
        val effectiveVirtualizer = if (is360Active) {
            maxOf(masterVirtualizer, width360)
        } else {
            masterVirtualizer
        }.coerceIn(0f, 100f)

        val effectiveSurround = if (is360Active) {
            maxOf(masterSurround, (width360 * 0.85f) + rearBoost)
        } else {
            masterSurround
        }.coerceIn(0f, 100f)

        virtualizer?.let { virt ->
            try {
                if (!isEngineEnabled || effectiveVirtualizer <= 0f) {
                    virt.enabled = false
                } else {
                    virt.enabled = true
                    if (virt.strengthSupported) {
                        val strength = ((effectiveVirtualizer / 100f) * 1000f).toInt().coerceIn(0, 1000)
                        virt.setStrength(strength.toShort())
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error sync Virtualizer: ${e.message}")
            }
        }

        surroundReverb?.let { rev ->
            try {
                if (!isEngineEnabled || effectiveSurround <= 0f) {
                    rev.enabled = false
                } else {
                    rev.enabled = true
                    val ratio = effectiveSurround / 100f
                    val wetLevel = (-2500 + (ratio * 2100)).toInt().coerceIn(-2500, -300).toShort()
                    val decay = (350 + (ratio * 850)).toInt().coerceIn(350, 1200)

                    rev.reverbLevel = wetLevel
                    rev.reflectionsLevel = (wetLevel + 200).coerceAtMost(-200).toShort()
                    rev.decayTime = decay
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error sync EnvironmentalReverb: ${e.message}")
            }
        }
    }

    fun release() {
        try { virtualizer?.release() } catch (_: Exception) {}
        try { surroundReverb?.release() } catch (_: Exception) {}
        virtualizer = null
        surroundReverb = null
    }
}

package com.rr.proeq.modules

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.max

class ProModulesViewModel : ViewModel() {

    private val _state = MutableStateFlow(ProModulesState())
    val state: StateFlow<ProModulesState> = _state.asStateFlow()

    private val _meters = MutableStateFlow(ProModuleMeters())
    val meters: StateFlow<ProModuleMeters> = _meters.asStateFlow()

    fun syncWithAdapter(adapter: ProModulesDspAdapter) {
        pushToDsp(_state.value, adapter)
    }

    /** Restore persisted module settings without requiring the audio service to be ready yet. */
    fun restoreJson(rawJson: String): Boolean = runCatching {
        _state.value = ProModulesState.fromJson(rawJson, _state.value)
        true
    }.getOrDefault(false)

    fun toggleBypassAll(adapter: ProModulesDspAdapter) {
        updateState(adapter) { it.copy(bypassAll = !it.bypassAll) }
    }

    fun setMultibandCompressorEnabled(enabled: Boolean, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(multibandCompressor = it.multibandCompressor.copy(enabled = enabled)) }

    fun setMultibandBand(band: String, thresholdDb: Float? = null, ratio: Float? = null, adapter: ProModulesDspAdapter) =
        updateState(adapter) {
            val current = it.multibandCompressor
            val next = when (band) {
                "low" -> current.copy(
                    lowThresholdDb = thresholdDb?.coerceIn(-40f, 0f) ?: current.lowThresholdDb,
                    lowRatio = ratio?.coerceIn(1f, 12f) ?: current.lowRatio
                )
                "mid" -> current.copy(
                    midThresholdDb = thresholdDb?.coerceIn(-40f, 0f) ?: current.midThresholdDb,
                    midRatio = ratio?.coerceIn(1f, 12f) ?: current.midRatio
                )
                else -> current.copy(
                    highThresholdDb = thresholdDb?.coerceIn(-40f, 0f) ?: current.highThresholdDb,
                    highRatio = ratio?.coerceIn(1f, 12f) ?: current.highRatio
                )
            }
            it.copy(multibandCompressor = next)
        }

    fun applyQuickPreset(preset: ProModulesQuickPreset, adapter: ProModulesDspAdapter) {
        updateState(adapter) { current ->
            val next = preset.buildState(current.maskingConfig)
            val baseEq = adapter.getBase31BandEqDb()
            next.copy(
                detectedConflicts = ProModulesDspEngine.analyzeFrequencyMasking(baseEq, next),
                lastScanDone = true
            )
        }
    }

    fun resetAll(adapter: ProModulesDspAdapter) {
        updateState(adapter) { ProModulesState() }
    }

    // --- 1) Bass Enhancement ---
    fun setBassEnabled(enabled: Boolean, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(bassEnhancement = it.bassEnhancement.copy(enabled = enabled)) }

    fun setBassAmount(amount: Float, adapter: ProModulesDspAdapter) =
        updateState(adapter) {
            val v = amount.coerceIn(0f, 100f)
            it.copy(bassEnhancement = it.bassEnhancement.copy(amount = v, enabled = if (v > 0f) true else it.bassEnhancement.enabled))
        }

    fun setBassFocusHz(hz: Float, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(bassEnhancement = it.bassEnhancement.copy(focusHz = hz.coerceIn(35f, 120f))) }

    fun setBassTightGuard(tight: Boolean, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(bassEnhancement = it.bassEnhancement.copy(tightSubGuard = tight)) }

    // --- 2) Analog Warmth ---
    fun setWarmthEnabled(enabled: Boolean, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(analogWarmth = it.analogWarmth.copy(enabled = enabled)) }

    fun setWarmthAmount(amount: Float, adapter: ProModulesDspAdapter) =
        updateState(adapter) {
            val v = amount.coerceIn(0f, 100f)
            it.copy(analogWarmth = it.analogWarmth.copy(amount = v, enabled = if (v > 0f) true else it.analogWarmth.enabled))
        }

    fun setWarmthCharacter(character: WarmthCharacter, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(analogWarmth = it.analogWarmth.copy(character = character)) }

    // --- 3) Harmonic Generator ---
    fun setHarmonicEnabled(enabled: Boolean, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(harmonicGenerator = it.harmonicGenerator.copy(enabled = enabled)) }

    fun setHarmonicAmount(amount: Float, adapter: ProModulesDspAdapter) =
        updateState(adapter) {
            val v = amount.coerceIn(0f, 100f)
            it.copy(harmonicGenerator = it.harmonicGenerator.copy(amount = v, enabled = if (v > 0f) true else it.harmonicGenerator.enabled))
        }

    fun setHarmonicFocusHz(hz: Float, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(harmonicGenerator = it.harmonicGenerator.copy(focusHz = hz.coerceIn(1200f, 10000f))) }

    fun setHarmonicOddEvenMix(mix: Float, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(harmonicGenerator = it.harmonicGenerator.copy(oddEvenMix = mix.coerceIn(0f, 100f))) }

    // --- 4) Punch Control ---
    fun setPunchEnabled(enabled: Boolean, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(punchControl = it.punchControl.copy(enabled = enabled)) }

    fun setPunchAmount(amount: Float, adapter: ProModulesDspAdapter) =
        updateState(adapter) {
            val v = amount.coerceIn(0f, 100f)
            it.copy(punchControl = it.punchControl.copy(amount = v, enabled = if (v > 0f) true else it.punchControl.enabled))
        }

    fun setPunchAttackMs(ms: Float, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(punchControl = it.punchControl.copy(attackMs = ms.coerceIn(2f, 60f))) }

    fun setPunchReleaseMs(ms: Float, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(punchControl = it.punchControl.copy(releaseMs = ms.coerceIn(35f, 400f))) }

    fun setPunchMode(mode: PunchMode, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(punchControl = it.punchControl.copy(mode = mode)) }

    // --- 5) De-Esser ---
    fun setDeEsserEnabled(enabled: Boolean, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(deEsser = it.deEsser.copy(enabled = enabled)) }

    fun setDeEsserAmount(amount: Float, adapter: ProModulesDspAdapter) =
        updateState(adapter) {
            val v = amount.coerceIn(0f, 100f)
            it.copy(deEsser = it.deEsser.copy(amount = v, enabled = if (v > 0f) true else it.deEsser.enabled))
        }

    fun setDeEsserFrequencyHz(hz: Float, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(deEsser = it.deEsser.copy(frequencyHz = hz.coerceIn(4000f, 9000f))) }

    fun setDeEsserWidth(width: DeEsserWidth, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(deEsser = it.deEsser.copy(width = width)) }

    // --- 6) Frequency Masking Assistant ---
    fun setMaskingEnabled(enabled: Boolean, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(maskingConfig = it.maskingConfig.copy(enabled = enabled)) }

    fun setMaskingSensitivity(sensitivity: Float, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(maskingConfig = it.maskingConfig.copy(sensitivity = sensitivity.coerceIn(10f, 100f))) }

    fun setMaskingMaxCutDb(maxCutDb: Float, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(maskingConfig = it.maskingConfig.copy(maxCutDb = maxCutDb.coerceIn(1f, 7.5f))) }

    fun setMaskingProtectVocals(protect: Boolean, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(maskingConfig = it.maskingConfig.copy(protectVocals = protect)) }

    fun setMaskingSafeClamp(safeClamp: Boolean, adapter: ProModulesDspAdapter) =
        updateState(adapter) { it.copy(maskingConfig = it.maskingConfig.copy(autoSafeClamp = safeClamp)) }

    fun scanMasking(adapter: ProModulesDspAdapter) {
        val baseEq = adapter.getBase31BandEqDb()
        val current = _state.value
        val conflicts = ProModulesDspEngine.analyzeFrequencyMasking(baseEq, current)
        val next = current.copy(detectedConflicts = conflicts, lastScanDone = true)
        _state.value = next
        _meters.value = ProModulesDspEngine.buildMeterReadings(baseEq, next)
    }

    fun applyMaskingFix(adapter: ProModulesDspAdapter) {
        val baseEq = adapter.getBase31BandEqDb()
        val current = _state.value
        val conflicts = ProModulesDspEngine.analyzeFrequencyMasking(baseEq, current)
        val fixOffsets = ProModulesDspEngine.buildMaskingFixOffsets(conflicts, current.maskingConfig)
        val boostDeEsser = conflicts.any { it.recommendDeEsser }
        val nextDeEsser = if (boostDeEsser) {
            current.deEsser.copy(enabled = true, amount = max(current.deEsser.amount, 38f))
        } else {
            current.deEsser
        }
        val next = current.copy(
            maskingConfig = current.maskingConfig.copy(enabled = true),
            deEsser = nextDeEsser,
            detectedConflicts = conflicts,
            appliedMaskingOffsetsDb = fixOffsets,
            lastScanDone = true
        )
        _state.value = next
        pushToDsp(next, adapter)
    }

    fun clearMaskingFix(adapter: ProModulesDspAdapter) {
        updateState(adapter) { it.copy(appliedMaskingOffsetsDb = emptyMap()) }
    }

    // --- Import / Export JSON (Gemini AI Preset Bridge & DB lokal) ---
    fun importJson(rawJson: String, adapter: ProModulesDspAdapter): Boolean {
        return runCatching {
            val next = ProModulesState.fromJson(rawJson, _state.value)
            val baseEq = adapter.getBase31BandEqDb()
            val scanned = next.copy(
                detectedConflicts = ProModulesDspEngine.analyzeFrequencyMasking(baseEq, next),
                lastScanDone = true
            )
            _state.value = scanned
            pushToDsp(scanned, adapter)
            true
        }.getOrDefault(false)
    }

    fun exportJson(pretty: Boolean = true): String =
        _state.value.toJson(if (pretty) 2 else 0)

    private fun updateState(adapter: ProModulesDspAdapter, transform: (ProModulesState) -> ProModulesState) {
        _state.update { transform(it) }
        pushToDsp(_state.value, adapter)
    }

    private fun pushToDsp(next: ProModulesState, adapter: ProModulesDspAdapter) {
        val baseEq = adapter.getBase31BandEqDb()
        val offsets = ProModulesDspEngine.computeEqOffsetsDb(next, baseEq)
        val hint = ProModulesDspEngine.computeDynamicsHint(next)
        _meters.value = ProModulesDspEngine.buildMeterReadings(baseEq, next)
        adapter.onApplyProModules(offsets, hint)
        adapter.onProModulesStateChanged(next.toJson())
    }
}

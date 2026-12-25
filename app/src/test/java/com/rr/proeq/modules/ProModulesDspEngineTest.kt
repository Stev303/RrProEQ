package com.rr.proeq.modules

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ProModulesDspEngineTest {

    @Test
    fun bypassAllReturnsZeroOffsets() {
        val state = ProModulesState(bypassAll = true)
        val offsets = ProModulesDspEngine.computeEqOffsetsDb(state, ProModulesConstants.emptyBandMap())
        assertTrue(offsets.values.all { abs(it) < 0.0001f })
    }

    @Test
    fun bassEnhancementBoostsItsFocusBand() {
        val state = ProModulesState(
            bassEnhancement = BassEnhancementConfig(
                enabled = true,
                amount = 60f,
                focusHz = 63f,
                tightSubGuard = true
            )
        )
        val offsets = ProModulesDspEngine.computeEqOffsetsDb(state, ProModulesConstants.emptyBandMap())
        assertTrue((offsets[63f] ?: 0f) > 0f)
        assertTrue((offsets[63f] ?: 0f) <= 8f)
    }

    @Test
    fun deEsserReducesItsTargetBand() {
        val state = ProModulesState(
            deEsser = DeEsserConfig(
                enabled = true,
                amount = 60f,
                frequencyHz = 6300f,
                width = DeEsserWidth.NARROW
            )
        )
        val offsets = ProModulesDspEngine.computeEqOffsetsDb(state, ProModulesConstants.emptyBandMap())
        assertTrue((offsets[6300f] ?: 0f) < 0f)
    }

    @Test
    fun pcmProcessorKeepsOutputFiniteAndBounded() {
        val processor = ProModulesDspEngine.RealtimePcmProcessor(48000)
        val state = ProModulesState(
            bassEnhancement = BassEnhancementConfig(true, 45f, 63f, true),
            analogWarmth = AnalogWarmthConfig(true, 35f, WarmthCharacter.TAPE),
            harmonicGenerator = HarmonicGeneratorConfig(true, 25f, 3200f, 40f),
            punchControl = PunchControlConfig(true, 30f, 12f, 100f, PunchMode.TIGHT_PUNCH),
            deEsser = DeEsserConfig(true, 35f, 6300f, DeEsserWidth.NARROW)
        )
        val buffer = FloatArray(4096) { index ->
            (0.85f * kotlin.math.sin(2.0 * Math.PI * 440.0 * index / 48000.0)).toFloat()
        }

        processor.processInPlace(buffer, state)

        assertTrue(buffer.all { it.isFinite() && it in -1f..1f })
    }
}

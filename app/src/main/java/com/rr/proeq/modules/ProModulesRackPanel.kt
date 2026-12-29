package com.rr.proeq.modules

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.proeq.ui.components.prismaticMenuMotion
import com.rr.proeq.ui.components.studioRackChrome
import com.rr.proeq.ui.theme.LocalRrPalette
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ProModulesRackPanel(
    viewModel: ProModulesViewModel,
    adapter: ProModulesDspAdapter,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsState()
    val meters by viewModel.meters.collectAsState()

    var expandBass by remember { mutableStateOf(true) }
    var expandWarmth by remember { mutableStateOf(true) }
    var expandHarmonic by remember { mutableStateOf(false) }
    var expandPunch by remember { mutableStateOf(false) }
    var expandDeEsser by remember { mutableStateOf(false) }
    var expandMasking by remember { mutableStateOf(true) }
    var expandMultiband by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth().prismaticMenuMotion(intensity = 0.3f).studioRackChrome(LocalRrPalette.current.accentPrimary),
        shape = RoundedCornerShape(14.dp),
        color = LocalRrPalette.current.panel,
        border = BorderStroke(1.dp, LocalRrPalette.current.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header utama rack
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (state.bypassAll) LocalRrPalette.current.border else LocalRrPalette.current.accentPrimary)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "PRO DSP MODULES",
                        color = LocalRrPalette.current.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    RackPillButton(
                        label = if (state.bypassAll) "BYPASSED" else "ACTIVE",
                        active = !state.bypassAll,
                        activeColor = LocalRrPalette.current.accentPrimary,
                        onClick = { viewModel.toggleBypassAll(adapter) }
                    )
                    RackPillButton(
                        label = "RESET",
                        active = false,
                        activeColor = LocalRrPalette.current.accentSecondary,
                        onClick = { viewModel.resetAll(adapter) }
                    )
                }
            }

            // Instrument and karaoke profile selectors
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("PRESET DSP", color = LocalRrPalette.current.textMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                QuickPresetRow(
                    presets = listOf(ProModulesQuickPreset.FLAT, ProModulesQuickPreset.VOCAL_CLEAN, ProModulesQuickPreset.WARM_STUDIO, ProModulesQuickPreset.PUNCHY_BASS, ProModulesQuickPreset.BRIGHT_AIR),
                    adapter = adapter,
                    viewModel = viewModel
                )
                Text("PENGATURAN INSTRUMEN", color = LocalRrPalette.current.textMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                QuickPresetRow(
                    presets = listOf(ProModulesQuickPreset.KICK_DRUM, ProModulesQuickPreset.BASS_INSTRUMENT, ProModulesQuickPreset.SNARE_DRUM, ProModulesQuickPreset.HI_HAT_CYMBAL, ProModulesQuickPreset.GUITAR, ProModulesQuickPreset.KEYBOARD_PIANO, ProModulesQuickPreset.STRING_PAD, ProModulesQuickPreset.OTHER_INSTRUMENT),
                    adapter = adapter,
                    viewModel = viewModel
                )
                Text("PRESET KARAOKE", color = LocalRrPalette.current.textMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                QuickPresetRow(
                    presets = listOf(ProModulesQuickPreset.DANGDUT_KOPLO, ProModulesQuickPreset.DANGDUT_ORIGINAL, ProModulesQuickPreset.POP_INDONESIA, ProModulesQuickPreset.ROCK, ProModulesQuickPreset.SLOW_ROCK, ProModulesQuickPreset.REGGAE, ProModulesQuickPreset.CAMPURSARI, ProModulesQuickPreset.ACOUSTIC, ProModulesQuickPreset.DJ_REMIX, ProModulesQuickPreset.HOUSE_MUSIC, ProModulesQuickPreset.KARAOKE_PRO, ProModulesQuickPreset.LIVE_STREAM),
                    adapter = adapter,
                    viewModel = viewModel
                )
            }

            // 1) BASS ENHANCEMENT
            ModuleCard(
                title = "BASS ENHANCEMENT",
                badgeText = "${state.bassEnhancement.amount.roundToInt()}%",
                enabled = state.bassEnhancement.enabled && !state.bypassAll,
                accent = LocalRrPalette.current.accentSecondary,
                expanded = expandBass,
                meterFraction = meters.bassDrivePct / 100f,
                onToggleEnabled = { viewModel.setBassEnabled(!state.bassEnhancement.enabled, adapter) },
                onToggleExpand = { expandBass = !expandBass }
            ) {
                RackSliderRow(
                    label = "Amount",
                    valueText = "${state.bassEnhancement.amount.roundToInt()}%",
                    value = state.bassEnhancement.amount,
                    range = 0f..100f,
                    accent = LocalRrPalette.current.accentSecondary,
                    onValueChange = { viewModel.setBassAmount(it, adapter) }
                )
                RackSliderRow(
                    label = "Focus",
                    valueText = "${state.bassEnhancement.focusHz.roundToInt()} Hz",
                    value = state.bassEnhancement.focusHz,
                    range = 35f..120f,
                    accent = LocalRrPalette.current.accentPrimary,
                    onValueChange = { viewModel.setBassFocusHz(it, adapter) }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RackChip(
                        text = "Tight Sub Guard (<32 Hz)",
                        selected = state.bassEnhancement.tightSubGuard,
                        color = LocalRrPalette.current.accentTertiary,
                        onClick = { viewModel.setBassTightGuard(!state.bassEnhancement.tightSubGuard, adapter) }
                    )
                }
            }

            // 2) ANALOG WARMTH
            ModuleCard(
                title = "ANALOG WARMTH",
                badgeText = "${state.analogWarmth.character.label.uppercase()} · ${state.analogWarmth.amount.roundToInt()}%",
                enabled = state.analogWarmth.enabled && !state.bypassAll,
                accent = LocalRrPalette.current.accentSecondary,
                expanded = expandWarmth,
                meterFraction = meters.warmthSatPct / 100f,
                onToggleEnabled = { viewModel.setWarmthEnabled(!state.analogWarmth.enabled, adapter) },
                onToggleExpand = { expandWarmth = !expandWarmth }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WarmthCharacter.values().forEach { ch ->
                        RackChip(
                            text = ch.label,
                            selected = state.analogWarmth.character == ch,
                            color = LocalRrPalette.current.accentSecondary,
                            onClick = { viewModel.setWarmthCharacter(ch, adapter) }
                        )
                    }
                }
                RackSliderRow(
                    label = "Saturation",
                    valueText = "${state.analogWarmth.amount.roundToInt()}%",
                    value = state.analogWarmth.amount,
                    range = 0f..100f,
                    accent = LocalRrPalette.current.accentSecondary,
                    onValueChange = { viewModel.setWarmthAmount(it, adapter) }
                )
            }

            // 3) HARMONIC GENERATOR
            ModuleCard(
                title = "HARMONIC GENERATOR",
                badgeText = "${state.harmonicGenerator.amount.roundToInt()}%",
                enabled = state.harmonicGenerator.enabled && !state.bypassAll,
                accent = LocalRrPalette.current.accentPrimary,
                expanded = expandHarmonic,
                meterFraction = meters.harmonicSheenPct / 100f,
                onToggleEnabled = { viewModel.setHarmonicEnabled(!state.harmonicGenerator.enabled, adapter) },
                onToggleExpand = { expandHarmonic = !expandHarmonic }
            ) {
                RackSliderRow(
                    label = "Drive",
                    valueText = "${state.harmonicGenerator.amount.roundToInt()}%",
                    value = state.harmonicGenerator.amount,
                    range = 0f..100f,
                    accent = LocalRrPalette.current.accentPrimary,
                    onValueChange = { viewModel.setHarmonicAmount(it, adapter) }
                )
                RackSliderRow(
                    label = "Focus",
                    valueText = "${state.harmonicGenerator.focusHz.roundToInt()} Hz",
                    value = state.harmonicGenerator.focusHz,
                    range = 1200f..10000f,
                    accent = LocalRrPalette.current.accentSecondary,
                    onValueChange = { viewModel.setHarmonicFocusHz(it, adapter) }
                )
                RackSliderRow(
                    label = "Even / Odd",
                    valueText = "${state.harmonicGenerator.oddEvenMix.roundToInt()}% Odd",
                    value = state.harmonicGenerator.oddEvenMix,
                    range = 0f..100f,
                    accent = LocalRrPalette.current.accentPrimary,
                    onValueChange = { viewModel.setHarmonicOddEvenMix(it, adapter) }
                )
            }

            // 4) PUNCH CONTROL
            ModuleCard(
                title = "PUNCH CONTROL",
                badgeText = "${state.punchControl.mode.label.uppercase()} · ${state.punchControl.amount.roundToInt()}%",
                enabled = state.punchControl.enabled && !state.bypassAll,
                accent = LocalRrPalette.current.accentPrimary,
                expanded = expandPunch,
                meterFraction = meters.punchDeltaPct / 100f,
                onToggleEnabled = { viewModel.setPunchEnabled(!state.punchControl.enabled, adapter) },
                onToggleExpand = { expandPunch = !expandPunch }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PunchMode.values().forEach { mode ->
                        RackChip(
                            text = mode.label,
                            selected = state.punchControl.mode == mode,
                            color = LocalRrPalette.current.accentPrimary,
                            onClick = { viewModel.setPunchMode(mode, adapter) }
                        )
                    }
                }
                RackSliderRow(
                    label = "Punch",
                    valueText = "${state.punchControl.amount.roundToInt()}%",
                    value = state.punchControl.amount,
                    range = 0f..100f,
                    accent = LocalRrPalette.current.accentPrimary,
                    onValueChange = { viewModel.setPunchAmount(it, adapter) }
                )
                RackSliderRow(
                    label = "Attack",
                    valueText = "${state.punchControl.attackMs.roundToInt()} ms",
                    value = state.punchControl.attackMs,
                    range = 2f..60f,
                    accent = LocalRrPalette.current.accentSecondary,
                    onValueChange = { viewModel.setPunchAttackMs(it, adapter) }
                )
                RackSliderRow(
                    label = "Release",
                    valueText = "${state.punchControl.releaseMs.roundToInt()} ms",
                    value = state.punchControl.releaseMs,
                    range = 35f..400f,
                    accent = LocalRrPalette.current.accentSecondary,
                    onValueChange = { viewModel.setPunchReleaseMs(it, adapter) }
                )
            }

            // 5) DE-ESSER
            ModuleCard(
                title = "DE-ESSER",
                badgeText = if (meters.deEsserGrDb > 0f) "-${meters.deEsserGrDb} dB GR" else "${state.deEsser.frequencyHz.roundToInt()} Hz",
                enabled = state.deEsser.enabled && !state.bypassAll,
                accent = LocalRrPalette.current.danger,
                expanded = expandDeEsser,
                meterFraction = (meters.deEsserGrDb / 9f).coerceIn(0f, 1f),
                onToggleEnabled = { viewModel.setDeEsserEnabled(!state.deEsser.enabled, adapter) },
                onToggleExpand = { expandDeEsser = !expandDeEsser }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeEsserWidth.values().forEach { width ->
                        RackChip(
                            text = width.label,
                            selected = state.deEsser.width == width,
                            color = LocalRrPalette.current.danger,
                            onClick = { viewModel.setDeEsserWidth(width, adapter) }
                        )
                    }
                }
                RackSliderRow(
                    label = "Reduction",
                    valueText = "${state.deEsser.amount.roundToInt()}%",
                    value = state.deEsser.amount,
                    range = 0f..100f,
                    accent = LocalRrPalette.current.danger,
                    onValueChange = { viewModel.setDeEsserAmount(it, adapter) }
                )
                RackSliderRow(
                    label = "Sibilance",
                    valueText = "${state.deEsser.frequencyHz.roundToInt()} Hz",
                    value = state.deEsser.frequencyHz,
                    range = 4000f..9000f,
                    accent = LocalRrPalette.current.accentSecondary,
                    onValueChange = { viewModel.setDeEsserFrequencyHz(it, adapter) }
                )
            }

            // THREE-BAND MUSIC COMPRESSOR
            ModuleCard(
                title = "MULTI-BAND MUSIC COMPRESSOR",
                badgeText = if (state.multibandCompressor.enabled) "3 BAND" else "BYPASS",
                enabled = state.multibandCompressor.enabled && !state.bypassAll,
                accent = LocalRrPalette.current.accentPrimary,
                expanded = expandMultiband,
                meterFraction = if (state.multibandCompressor.enabled) 0.35f else 0f,
                onToggleEnabled = { viewModel.setMultibandCompressorEnabled(!state.multibandCompressor.enabled, adapter) },
                onToggleExpand = { expandMultiband = !expandMultiband }
            ) {
                listOf(
                    Triple("LOW", "low", state.multibandCompressor.lowThresholdDb to state.multibandCompressor.lowRatio),
                    Triple("MID", "mid", state.multibandCompressor.midThresholdDb to state.multibandCompressor.midRatio),
                    Triple("HIGH", "high", state.multibandCompressor.highThresholdDb to state.multibandCompressor.highRatio)
                ).forEach { (title, band, values) ->
                    Text(title, color = LocalRrPalette.current.accentSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    RackSliderRow(
                        label = "Threshold",
                        valueText = "${values.first.toInt()} dB",
                        value = values.first,
                        range = -40f..0f,
                        accent = LocalRrPalette.current.accentSecondary,
                        onValueChange = { viewModel.setMultibandBand(band, thresholdDb = it, adapter = adapter) }
                    )
                    RackSliderRow(
                        label = "Ratio",
                        valueText = String.format("%.1f:1", values.second),
                        value = values.second,
                        range = 1f..12f,
                        accent = LocalRrPalette.current.accentPrimary,
                        onValueChange = { viewModel.setMultibandBand(band, ratio = it, adapter = adapter) }
                    )
                }
                Text("Low, mid, dan high mengontrol kompresi tiga pita audio sistem.", color = LocalRrPalette.current.textMuted, fontSize = 9.sp)
            }

            // 6) FREQUENCY MASKING ASSISTANT (100% analisis kurva lokal, tanpa mikrofon)
            ModuleCard(
                title = "FREQUENCY MASKING ASSISTANT",
                badgeText = if (state.detectedConflicts.isEmpty()) "CLEAN" else "${state.detectedConflicts.size} ISU",
                enabled = state.maskingConfig.enabled && !state.bypassAll,
                accent = LocalRrPalette.current.accentTertiary,
                expanded = expandMasking,
                meterFraction = (state.detectedConflicts.size / 5f).coerceIn(0f, 1f),
                onToggleEnabled = { viewModel.setMaskingEnabled(!state.maskingConfig.enabled, adapter) },
                onToggleExpand = { expandMasking = !expandMasking }
            ) {
                RackSliderRow(
                    label = "Sensitivitas",
                    valueText = "${state.maskingConfig.sensitivity.roundToInt()}%",
                    value = state.maskingConfig.sensitivity,
                    range = 10f..100f,
                    accent = LocalRrPalette.current.accentTertiary,
                    onValueChange = { viewModel.setMaskingSensitivity(it, adapter) }
                )
                RackSliderRow(
                    label = "Batas Cut",
                    valueText = "-${String.format(Locale.US, "%.1f", state.maskingConfig.maxCutDb)} dB",
                    value = state.maskingConfig.maxCutDb,
                    range = 1f..7.5f,
                    accent = LocalRrPalette.current.accentSecondary,
                    onValueChange = { viewModel.setMaskingMaxCutDb(it, adapter) }
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RackChip(
                        text = "Lindungi Vokal",
                        selected = state.maskingConfig.protectVocals,
                        color = LocalRrPalette.current.accentPrimary,
                        onClick = { viewModel.setMaskingProtectVocals(!state.maskingConfig.protectVocals, adapter) }
                    )
                    RackChip(
                        text = "Safe Limiter Clamp",
                        selected = state.maskingConfig.autoSafeClamp,
                        color = LocalRrPalette.current.accentTertiary,
                        onClick = { viewModel.setMaskingSafeClamp(!state.maskingConfig.autoSafeClamp, adapter) }
                    )
                }

                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.scanMasking(adapter) },
                        modifier = Modifier.weight(1f).height(36.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, LocalRrPalette.current.accentPrimary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalRrPalette.current.accentPrimary)
                    ) {
                        Text("Pindai Kurva", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { viewModel.applyMaskingFix(adapter) },
                        modifier = Modifier.weight(1f).height(36.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LocalRrPalette.current.accentTertiary,
                            contentColor = LocalRrPalette.current.chassis
                        )
                    ) {
                        Text("Terapkan Fix", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (state.appliedMaskingOffsetsDb.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { viewModel.clearMaskingFix(adapter) },
                        modifier = Modifier.fillMaxWidth().height(34.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, LocalRrPalette.current.accentSecondary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalRrPalette.current.accentSecondary)
                    ) {
                        Text("Batalkan / Undo Cut Masking", fontSize = 11.sp)
                    }
                }

                if (state.lastScanDone && state.detectedConflicts.isEmpty()) {
                    Text(
                        text = "Kurva seimbang — tidak ada tumpang tindih frekuensi yang berat.",
                        color = LocalRrPalette.current.accentTertiary,
                        fontSize = 11.sp
                    )
                } else {
                    state.detectedConflicts.forEach { conflict ->
                        val sevColor = when (conflict.severity) {
                            MaskingSeverity.HIGH -> LocalRrPalette.current.danger
                            MaskingSeverity.MEDIUM -> LocalRrPalette.current.accentSecondary
                            MaskingSeverity.LOW -> LocalRrPalette.current.accentPrimary
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(LocalRrPalette.current.chassis)
                                .border(1.dp, sevColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${conflict.title} (${conflict.rangeLabel})",
                                    color = LocalRrPalette.current.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${conflict.suggestedCutDb} dB",
                                    color = sevColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = conflict.description,
                                color = LocalRrPalette.current.textMuted,
                                fontSize = 10.sp,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun QuickPresetRow(
    presets: List<ProModulesQuickPreset>,
    adapter: ProModulesDspAdapter,
    viewModel: ProModulesViewModel
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        presets.forEach { preset ->
            RackChip(
                text = preset.label,
                selected = false,
                color = LocalRrPalette.current.accentSecondary,
                onClick = { viewModel.applyQuickPreset(preset, adapter) }
            )
        }
    }
}

@Composable
private fun ModuleCard(
    title: String,
    badgeText: String,
    enabled: Boolean,
    accent: Color,
    expanded: Boolean,
    meterFraction: Float,
    onToggleEnabled: () -> Unit,
    onToggleExpand: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(LocalRrPalette.current.card, LocalRrPalette.current.panel, LocalRrPalette.current.card)))
            .studioRackChrome(accent, cornerRadius = 10.dp, subtle = true)
            .border(1.dp, if (enabled) accent.copy(alpha = 0.55f) else LocalRrPalette.current.border, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleExpand() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (enabled) accent else LocalRrPalette.current.textMuted)
                        .clickable { onToggleEnabled() }
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    color = if (enabled) LocalRrPalette.current.textPrimary else LocalRrPalette.current.textMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = badgeText,
                    color = if (enabled) accent else LocalRrPalette.current.textMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
                RackPillButton(
                    label = if (enabled) "ON" else "OFF",
                    active = enabled,
                    activeColor = accent,
                    onClick = onToggleEnabled
                )
            }
        }

        SegmentedLedBar(
            fraction = if (enabled) meterFraction else 0f,
            accent = accent,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
        )

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun RackSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = label, color = LocalRrPalette.current.textMuted, fontSize = 10.sp)
            Text(text = valueText, color = LocalRrPalette.current.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = LocalRrPalette.current.border
            ),
            modifier = Modifier.height(26.dp)
        )
    }
}

@Composable
private fun SegmentedLedBar(
    fraction: Float,
    accent: Color,
    modifier: Modifier = Modifier,
    segments: Int = 20
) {
    val palette = LocalRrPalette.current
    Canvas(modifier = modifier) {
        val gap = 2.dp.toPx()
        val segWidth = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(1f)
        val litCount = (fraction.coerceIn(0f, 1f) * segments).roundToInt()
        for (i in 0 until segments) {
            val isLit = i < litCount
            val color = when {
                !isLit -> palette.borderSubtle
                i >= segments - 2 -> palette.danger
                else -> accent
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (segWidth + gap), 0f),
                size = Size(segWidth, size.height),
                cornerRadius = CornerRadius(1.5f, 1.5f)
            )
        }
    }
}

@Composable
private fun RackPillButton(
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(Brush.verticalGradient(listOf(LocalRrPalette.current.card, if (active) activeColor.copy(alpha = 0.22f) else LocalRrPalette.current.chassis, LocalRrPalette.current.card)))
            .border(1.dp, if (active) activeColor else LocalRrPalette.current.border, RoundedCornerShape(5.dp))
            .clickable { onClick() }
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            color = if (active) activeColor else LocalRrPalette.current.textMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        )
    }
}

@Composable
private fun RackChip(
    text: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(Brush.verticalGradient(if (selected) listOf(color.copy(alpha = 0.2f), LocalRrPalette.current.card, color.copy(alpha = 0.1f)) else listOf(LocalRrPalette.current.card, LocalRrPalette.current.chassis, LocalRrPalette.current.card)))
            .border(1.dp, if (selected) color else LocalRrPalette.current.border, RoundedCornerShape(7.dp))
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            color = if (selected) color else LocalRrPalette.current.textMuted,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

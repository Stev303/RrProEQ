package com.rr.proeq.ui.screens

import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.proeq.model.CompressorState
import com.rr.proeq.model.MasterKnobsState
import com.rr.proeq.ui.components.CompressorCurveAndMeter
import com.rr.proeq.ui.components.StudioKnob
import com.rr.proeq.ui.components.prismaticMenuMotion
import com.rr.proeq.ui.components.studioRackChrome
import com.rr.proeq.ui.theme.LocalRrPalette
import com.rr.proeq.ui.theme.TabularNumStyle
import java.util.Locale

@Composable
fun DynamicsScreen(
    compressor: CompressorState,
    knobs: MasterKnobsState,
    gainReductionDb: Float,
    isPoweredOn: Boolean,
    onUpdateCompressor: (CompressorState) -> Unit,
    onUpdateKnobs: (MasterKnobsState) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRrPalette.current
    val compActive = isPoweredOn && compressor.enabled

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .prismaticMenuMotion(intensity = 0.24f),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Compressor Module Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(palette.panel, palette.card, palette.panel)))
                .studioRackChrome(palette.accentSecondary)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (compActive) palette.accentSecondary else palette.textMuted)
                        )
                        Text(
                            text = "STUDIO COMPRESSOR",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (compActive) palette.accentSecondary else palette.textSecondary,
                            letterSpacing = 0.6.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Ketuk nilai untuk input presisi • 2× tap reset",
                        fontSize = 10.5.sp,
                        color = palette.textSecondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (compressor.autoMakeup) palette.accentSecondary.copy(alpha = 0.20f)
                                else palette.card
                            )
                            .border(
                                1.dp,
                                if (compressor.autoMakeup) palette.accentSecondary else palette.borderSubtle,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onUpdateCompressor(compressor.copy(autoMakeup = !compressor.autoMakeup)) }
                            .padding(horizontal = 10.dp)
                    ) {
                        Text(
                            text = "AUTO GAIN",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (compressor.autoMakeup) palette.accentSecondary else palette.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = compressor.enabled,
                        onCheckedChange = { onUpdateCompressor(compressor.copy(enabled = it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accentSecondary,
                            uncheckedThumbColor = palette.textSecondary,
                            uncheckedTrackColor = palette.card
                        )
                    )
                }
            }

            CompressorCurveAndMeter(
                compressor = compressor,
                gainReductionDb = gainReductionDb,
                isPoweredOn = isPoweredOn
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StudioKnob(
                    label = "Threshold",
                    value = compressor.thresholdDb,
                    valueRange = -60f..0f,
                    defaultValue = -18f,
                    unitLabel = "dB",
                    valueFormatter = { String.format(Locale.US, "%.1f dB", it) },
                    onValueChange = { onUpdateCompressor(compressor.copy(thresholdDb = it)) },
                    accentColor = palette.accentSecondary,
                    knobSize = 70.dp,
                    enabled = compressor.enabled,
                    modifier = Modifier.weight(1f)
                )
                StudioKnob(
                    label = "Ratio",
                    value = compressor.ratio,
                    valueRange = 1f..20f,
                    defaultValue = 3.0f,
                    unitLabel = ":1",
                    valueFormatter = { String.format(Locale.US, "%.1f : 1", it) },
                    onValueChange = { onUpdateCompressor(compressor.copy(ratio = it)) },
                    accentColor = palette.accentSecondary,
                    knobSize = 70.dp,
                    enabled = compressor.enabled,
                    modifier = Modifier.weight(1f)
                )
                StudioKnob(
                    label = "Makeup",
                    value = compressor.makeupGainDb,
                    valueRange = 0f..24f,
                    defaultValue = 0f,
                    unitLabel = "dB",
                    valueFormatter = { String.format(Locale.US, "+%.1f dB", it) },
                    onValueChange = { onUpdateCompressor(compressor.copy(makeupGainDb = it)) },
                    accentColor = palette.accentSecondary,
                    knobSize = 70.dp,
                    enabled = compressor.enabled,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StudioKnob(
                    label = "Attack",
                    value = compressor.attackMs,
                    valueRange = 0.1f..200f,
                    defaultValue = 15f,
                    unitLabel = "ms",
                    valueFormatter = { String.format(Locale.US, "%.1f ms", it) },
                    onValueChange = { onUpdateCompressor(compressor.copy(attackMs = it)) },
                    accentColor = palette.accentPrimary,
                    knobSize = 70.dp,
                    enabled = compressor.enabled,
                    modifier = Modifier.weight(1f)
                )
                StudioKnob(
                    label = "Release",
                    value = compressor.releaseMs,
                    valueRange = 10f..1000f,
                    defaultValue = 120f,
                    unitLabel = "ms",
                    valueFormatter = { String.format(Locale.US, "%.0f ms", it) },
                    onValueChange = { onUpdateCompressor(compressor.copy(releaseMs = it)) },
                    accentColor = palette.accentPrimary,
                    knobSize = 70.dp,
                    enabled = compressor.enabled,
                    modifier = Modifier.weight(1f)
                )
                StudioKnob(
                    label = "Knee",
                    value = compressor.kneeDb,
                    valueRange = 0f..24f,
                    defaultValue = 6f,
                    unitLabel = "dB",
                    valueFormatter = { String.format(Locale.US, "%.1f dB", it) },
                    onValueChange = { onUpdateCompressor(compressor.copy(kneeDb = it)) },
                    accentColor = palette.accentPrimary,
                    knobSize = 70.dp,
                    enabled = compressor.enabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Master Enhancer & Spatial Stage (spacious 2x2 grid!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(palette.panel, palette.card, palette.panel)))
                .studioRackChrome(palette.accentSpatial)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = "MASTER ENHANCER & SPATIAL STAGE",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.accentPrimary,
                    letterSpacing = 0.6.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Tata letak 2×2 lega agar mudah diputar di layar ponsel",
                    fontSize = 10.5.sp,
                    color = palette.textSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.recessed)
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(vertical = 10.dp)
                ) {
                    StudioKnob(
                        label = "Clarity",
                        value = knobs.clarity,
                        valueRange = 0f..100f,
                        defaultValue = 0f,
                        unitLabel = "%",
                        valueFormatter = { "${it.toInt()}%" },
                        onValueChange = { onUpdateKnobs(knobs.copy(clarity = it)) },
                        accentColor = palette.accentTertiary,
                        knobSize = 74.dp
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.recessed)
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(vertical = 10.dp)
                ) {
                    StudioKnob(
                        label = "Virtualizer",
                        value = knobs.virtualizer,
                        valueRange = 0f..100f,
                        defaultValue = 0f,
                        unitLabel = "%",
                        valueFormatter = { "${it.toInt()}%" },
                        onValueChange = { onUpdateKnobs(knobs.copy(virtualizer = it)) },
                        accentColor = palette.accentPrimary,
                        knobSize = 74.dp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.recessed)
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(vertical = 10.dp)
                ) {
                    StudioKnob(
                        label = "Limiter Ceil",
                        value = knobs.limiterCeilingDb,
                        valueRange = -12f..0f,
                        defaultValue = -0.3f,
                        unitLabel = "dB",
                        valueFormatter = { String.format(Locale.US, "%.1f dB", it) },
                        onValueChange = { onUpdateKnobs(knobs.copy(limiterCeilingDb = it)) },
                        accentColor = palette.danger,
                        knobSize = 74.dp
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.recessed)
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(vertical = 10.dp)
                ) {
                    StudioKnob(
                        label = "Surround",
                        value = knobs.surround,
                        valueRange = 0f..100f,
                        defaultValue = 0f,
                        unitLabel = "%",
                        valueFormatter = { "${it.toInt()}%" },
                        onValueChange = { onUpdateKnobs(knobs.copy(surround = it)) },
                        accentColor = palette.accentSpatial,
                        knobSize = 74.dp
                    )
                }
            }

            // Brickwall Limiter Drive Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.card)
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "BRICKWALL LIMITER DRIVE",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Dorong loudness maksimal dengan batas ceiling ${String.format(Locale.US, "%.1f dB", knobs.limiterCeilingDb)}",
                        style = TabularNumStyle,
                        fontSize = 10.5.sp,
                        color = palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StudioKnob(
                    label = "Drive",
                    value = knobs.limiterDriveDb,
                    valueRange = 0f..12f,
                    defaultValue = 0f,
                    unitLabel = "dB",
                    valueFormatter = { String.format(Locale.US, "+%.1f dB", it) },
                    onValueChange = { onUpdateKnobs(knobs.copy(limiterDriveDb = it)) },
                    accentColor = palette.danger,
                    knobSize = 58.dp
                )
            }
        }
    }
}

package com.rr.proeq.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.rr.proeq.ui.theme.StudioAmber
import com.rr.proeq.ui.theme.StudioBorderDark
import com.rr.proeq.ui.theme.StudioCardDark
import com.rr.proeq.ui.theme.StudioCyan
import com.rr.proeq.ui.theme.StudioEmerald
import com.rr.proeq.ui.theme.StudioPanelDark
import com.rr.proeq.ui.theme.StudioPurple
import com.rr.proeq.ui.theme.StudioRed
import com.rr.proeq.ui.theme.TextPrimary
import com.rr.proeq.ui.theme.TextSecondary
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
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioPanelDark)
                .border(1.dp, StudioBorderDark, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "STUDIO DYNAMICS COMPRESSOR",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = StudioAmber,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = "Ketuk angka/knob untuk ketik presisi • 2x tap untuk reset",
                        fontSize = 10.sp,
                        color = TextSecondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = compressor.autoMakeup,
                        onClick = { onUpdateCompressor(compressor.copy(autoMakeup = !compressor.autoMakeup)) },
                        label = { Text("AUTO GAIN", fontSize = 9.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioAmber.copy(alpha = 0.25f),
                            selectedLabelColor = StudioAmber,
                            containerColor = StudioCardDark,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier.height(26.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = compressor.enabled,
                        onCheckedChange = { onUpdateCompressor(compressor.copy(enabled = it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StudioAmber,
                            checkedTrackColor = StudioAmber.copy(alpha = 0.3f)
                        ),
                        modifier = Modifier.height(26.dp)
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
                    accentColor = StudioAmber,
                    enabled = compressor.enabled
                )
                StudioKnob(
                    label = "Ratio",
                    value = compressor.ratio,
                    valueRange = 1f..20f,
                    defaultValue = 3.0f,
                    unitLabel = ": 1",
                    valueFormatter = { String.format(Locale.US, "%.1f : 1", it) },
                    onValueChange = { onUpdateCompressor(compressor.copy(ratio = it)) },
                    accentColor = StudioAmber,
                    enabled = compressor.enabled
                )
                StudioKnob(
                    label = "Makeup",
                    value = compressor.makeupGainDb,
                    valueRange = 0f..24f,
                    defaultValue = 0f,
                    unitLabel = "dB",
                    valueFormatter = { String.format(Locale.US, "+%.1f dB", it) },
                    onValueChange = { onUpdateCompressor(compressor.copy(makeupGainDb = it)) },
                    accentColor = StudioAmber,
                    enabled = compressor.enabled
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
                    accentColor = StudioCyan,
                    enabled = compressor.enabled
                )
                StudioKnob(
                    label = "Release",
                    value = compressor.releaseMs,
                    valueRange = 10f..1000f,
                    defaultValue = 120f,
                    unitLabel = "ms",
                    valueFormatter = { String.format(Locale.US, "%.0f ms", it) },
                    onValueChange = { onUpdateCompressor(compressor.copy(releaseMs = it)) },
                    accentColor = StudioCyan,
                    enabled = compressor.enabled
                )
                StudioKnob(
                    label = "Knee",
                    value = compressor.kneeDb,
                    valueRange = 0f..24f,
                    defaultValue = 6f,
                    unitLabel = "dB",
                    valueFormatter = { String.format(Locale.US, "%.1f dB", it) },
                    onValueChange = { onUpdateCompressor(compressor.copy(kneeDb = it)) },
                    accentColor = StudioCyan,
                    enabled = compressor.enabled
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioPanelDark)
                .border(1.dp, StudioBorderDark, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = "MASTER ENHANCER & SPATIAL STAGE",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = StudioCyan,
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = "Ketuk knob / kotak angka untuk ketik nilai langsung",
                    fontSize = 10.sp,
                    color = TextSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StudioKnob(
                    label = "Clarity",
                    value = knobs.clarity,
                    valueRange = 0f..100f,
                    defaultValue = 0f,
                    unitLabel = "%",
                    valueFormatter = { "${it.toInt()}%" },
                    onValueChange = { onUpdateKnobs(knobs.copy(clarity = it)) },
                    accentColor = StudioEmerald,
                    knobSize = 66.dp,
                    modifier = Modifier.weight(1f)
                )
                StudioKnob(
                    label = "Virtualizer",
                    value = knobs.virtualizer,
                    valueRange = 0f..100f,
                    defaultValue = 0f,
                    unitLabel = "%",
                    valueFormatter = { "${it.toInt()}%" },
                    onValueChange = { onUpdateKnobs(knobs.copy(virtualizer = it)) },
                    accentColor = StudioCyan,
                    knobSize = 66.dp,
                    modifier = Modifier.weight(1f)
                )
                StudioKnob(
                    label = "Limiter",
                    value = knobs.limiterCeilingDb,
                    valueRange = -12f..0f,
                    defaultValue = -0.3f,
                    unitLabel = "dB",
                    valueFormatter = { String.format(Locale.US, "%.1f dB", it) },
                    onValueChange = { onUpdateKnobs(knobs.copy(limiterCeilingDb = it)) },
                    accentColor = StudioRed,
                    knobSize = 66.dp,
                    modifier = Modifier.weight(1f)
                )
                StudioKnob(
                    label = "Surround",
                    value = knobs.surround,
                    valueRange = 0f..100f,
                    defaultValue = 0f,
                    unitLabel = "%",
                    valueFormatter = { "${it.toInt()}%" },
                    onValueChange = { onUpdateKnobs(knobs.copy(surround = it)) },
                    accentColor = StudioPurple,
                    knobSize = 66.dp,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioCardDark)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "BRICKWALL LIMITER DRIVE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Dorong loudness maksimal dengan batas ceiling ${String.format(Locale.US, "%.1f dB", knobs.limiterCeilingDb)}",
                        fontSize = 10.sp,
                        color = TextSecondary
                    )
                }
                StudioKnob(
                    label = "Drive",
                    value = knobs.limiterDriveDb,
                    valueRange = 0f..12f,
                    defaultValue = 0f,
                    unitLabel = "dB",
                    valueFormatter = { String.format(Locale.US, "+%.1f dB", it) },
                    onValueChange = { onUpdateKnobs(knobs.copy(limiterDriveDb = it)) },
                    accentColor = StudioRed,
                    knobSize = 54.dp
                )
            }
        }
    }
}

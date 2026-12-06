package com.rr.proeq.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.proeq.model.EqBandState
import com.rr.proeq.model.FilterType
import com.rr.proeq.model.Iso31Bands
import com.rr.proeq.ui.components.EqCurveCanvas
import com.rr.proeq.ui.components.PrecisionNumericDialog
import com.rr.proeq.ui.theme.LocalRrPalette
import java.util.Locale
import kotlin.math.abs

private enum class EqNumericField {
    FREQUENCY, GAIN, Q_FACTOR
}

@Composable
fun EqScreen(
    bands: List<EqBandState>,
    spectrumMagnitudes: List<Float>,
    isPoweredOn: Boolean,
    onUpdateBand: (EqBandState) -> Unit,
    onResetFlat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRrPalette.current
    var selectedBandIndex by rememberSaveable { mutableIntStateOf(15) }
    val selectedBand = bands.getOrElse(selectedBandIndex) { bands.first() }
    val faderListState = rememberLazyListState()
    var activeNumericEdit by remember { mutableStateOf<EqNumericField?>(null) }

    LaunchedEffect(selectedBandIndex) {
        val targetScroll = (selectedBandIndex - 3).coerceIn(0, 30)
        faderListState.animateScrollToItem(targetScroll)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        EqCurveCanvas(
            bands = bands,
            selectedBandIndex = selectedBandIndex,
            spectrumMagnitudes = spectrumMagnitudes,
            isPoweredOn = isPoweredOn,
            onSelectBand = { selectedBandIndex = it },
            onUpdateBand = onUpdateBand
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        colors = listOf(palette.panel, palette.card.copy(alpha = 0.75f))
                    )
                )
                .border(1.dp, palette.border.copy(alpha = 0.9f), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(palette.accentSecondary.copy(alpha = 0.2f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "BAND ${selectedBand.index + 1}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF4CE0FF)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(palette.card)
                            .clickable { activeNumericEdit = EqNumericField.FREQUENCY }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${Iso31Bands.formatFreq(selectedBand.frequency)} Hz",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Ketik Frekuensi",
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(palette.card)
                            .clickable { activeNumericEdit = EqNumericField.GAIN }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%+.1f dB", selectedBand.gainDb),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (abs(selectedBand.gainDb) > 0.1f) palette.accentPrimary else palette.textSecondary
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Ketik Gain",
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val isoFreq = Iso31Bands.FREQUENCIES.getOrElse(selectedBand.index) { selectedBand.frequency }
                            onUpdateBand(selectedBand.copy(gainDb = 0f, qFactor = 1.41f, frequency = isoFreq))
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset Band",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Switch(
                        checked = selectedBand.enabled,
                        onCheckedChange = { onUpdateBand(selectedBand.copy(enabled = it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.accentPrimary,
                            checkedTrackColor = palette.accentPrimary.copy(alpha = 0.3f)
                        ),
                        modifier = Modifier.height(24.dp)
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(FilterType.entries) { type ->
                    val isSelected = selectedBand.filterType == type
                    FilterChip(
                        selected = isSelected,
                        onClick = { onUpdateBand(selectedBand.copy(filterType = type)) },
                        label = {
                            Text(
                                text = type.shortLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentPrimary.copy(alpha = 0.25f),
                            selectedLabelColor = palette.accentPrimary,
                            containerColor = palette.card,
                            labelColor = palette.textSecondary
                        ),
                        modifier = Modifier.height(26.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeNumericEdit = EqNumericField.GAIN },
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("GAIN", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
                        Text(String.format(Locale.US, "%+.1f dB", selectedBand.gainDb), fontSize = 9.sp, color = palette.accentPrimary)
                    }
                    Slider(
                        value = selectedBand.gainDb,
                        onValueChange = { onUpdateBand(selectedBand.copy(gainDb = it)) },
                        valueRange = -24f..24f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accentPrimary,
                            activeTrackColor = palette.accentPrimary,
                            inactiveTrackColor = palette.card
                        ),
                        modifier = Modifier.height(24.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeNumericEdit = EqNumericField.Q_FACTOR },
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Q-FACTOR", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
                        Text(String.format(Locale.US, "%.2f", selectedBand.qFactor), fontSize = 9.sp, color = Color(0xFF4CE0FF))
                    }
                    Slider(
                        value = selectedBand.qFactor,
                        onValueChange = { onUpdateBand(selectedBand.copy(qFactor = it)) },
                        valueRange = 0.1f..10.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accentSecondary,
                            activeTrackColor = palette.accentSecondary,
                            inactiveTrackColor = palette.card
                        ),
                        modifier = Modifier.height(24.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panel)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "31-BAND GRAPHIC FADERS (-24dB / +24dB)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textSecondary,
                    letterSpacing = 0.6.sp
                )
                Text(
                    text = "RESET FLAT",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.accentPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onResetFlat() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            LazyRow(
                state = faderListState,
                contentPadding = PaddingValues(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(bands, key = { it.index }) { band ->
                    val isSelected = band.index == selectedBandIndex
                    val isBoostedOrCut = abs(band.gainDb) > 0.15f

                    Column(
                        modifier = Modifier
                            .width(42.dp)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) palette.card else Color(0xFF14171C))
                            .border(
                                width = 1.dp,
                                color = if (isSelected) palette.accentSecondary else Color.Transparent,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable { selectedBandIndex = band.index }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (abs(band.gainDb) < 0.05f) "0.0" else String.format(Locale.US, "%+.1f", band.gainDb),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isSelected -> palette.accentSecondary
                                isBoostedOrCut -> palette.accentPrimary
                                else -> palette.textSecondary
                            },
                            maxLines = 1
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Slider(
                                value = band.gainDb,
                                onValueChange = {
                                    selectedBandIndex = band.index
                                    onUpdateBand(band.copy(gainDb = it))
                                },
                                valueRange = -24f..24f,
                                colors = SliderDefaults.colors(
                                    thumbColor = if (isSelected) palette.accentSecondary else palette.accentPrimary,
                                    activeTrackColor = palette.accentPrimary,
                                    inactiveTrackColor = Color(0xFF282E38)
                                ),
                                modifier = Modifier
                                    .graphicsLayer {
                                        rotationZ = 270f
                                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    }
                                    .layout { measurable, constraints ->
                                        val placeable = measurable.measure(
                                            Constraints(
                                                minWidth = constraints.minHeight,
                                                maxWidth = constraints.maxHeight,
                                                minHeight = constraints.minWidth,
                                                maxHeight = constraints.maxWidth
                                            )
                                        )
                                        layout(placeable.height, placeable.width) {
                                            placeable.place(
                                                x = -(placeable.width - placeable.height) / 2,
                                                y = -(placeable.height - placeable.width) / 2
                                            )
                                        }
                                    }
                                    .width(120.dp)
                                    .height(34.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        !band.enabled -> Color(0xFF334155)
                                        isBoostedOrCut -> palette.accentPrimary
                                        else -> Color(0xFF475569)
                                    }
                                )
                        )
                        Text(
                            text = Iso31Bands.formatFreq(band.frequency),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) palette.textPrimary else palette.textSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    activeNumericEdit?.let { field ->
        when (field) {
            EqNumericField.FREQUENCY -> {
                val isoFreq = Iso31Bands.FREQUENCIES.getOrElse(selectedBand.index) { selectedBand.frequency }
                PrecisionNumericDialog(
                    title = "BAND ${selectedBand.index + 1} FREQUENCY",
                    currentValue = selectedBand.frequency,
                    valueRange = 20f..20000f,
                    defaultValue = isoFreq,
                    unitLabel = "Hz",
                    accentColor = palette.accentPrimary,
                    onDismiss = { activeNumericEdit = null },
                    onConfirmValue = { newFreq ->
                        onUpdateBand(selectedBand.copy(frequency = newFreq))
                        activeNumericEdit = null
                    }
                )
            }
            EqNumericField.GAIN -> {
                PrecisionNumericDialog(
                    title = "BAND ${selectedBand.index + 1} GAIN",
                    currentValue = selectedBand.gainDb,
                    valueRange = -24f..24f,
                    defaultValue = 0f,
                    unitLabel = "dB",
                    accentColor = palette.accentPrimary,
                    onDismiss = { activeNumericEdit = null },
                    onConfirmValue = { newGain ->
                        onUpdateBand(selectedBand.copy(gainDb = newGain))
                        activeNumericEdit = null
                    }
                )
            }
            EqNumericField.Q_FACTOR -> {
                PrecisionNumericDialog(
                    title = "BAND ${selectedBand.index + 1} Q-FACTOR",
                    currentValue = selectedBand.qFactor,
                    valueRange = 0.1f..10.0f,
                    defaultValue = 1.41f,
                    unitLabel = "Q",
                    accentColor = palette.accentSecondary,
                    onDismiss = { activeNumericEdit = null },
                    onConfirmValue = { newQ ->
                        onUpdateBand(selectedBand.copy(qFactor = newQ))
                        activeNumericEdit = null
                    }
                )
            }
        }
    }
}
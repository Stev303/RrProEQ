package com.rr.proeq.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.proeq.model.EqBandState
import com.rr.proeq.model.FilterType
import com.rr.proeq.model.Iso31Bands
import com.rr.proeq.ui.components.CompactStereoLevelMeter
import com.rr.proeq.ui.components.EqCurveCanvas
import com.rr.proeq.ui.components.PrecisionNumericDialog
import com.rr.proeq.ui.components.prismaticMenuMotion
import com.rr.proeq.ui.components.studioRackChrome
import com.rr.proeq.ui.theme.LocalRrPalette
import com.rr.proeq.ui.theme.TabularNumStyle
import java.util.Locale
import kotlin.math.abs

private enum class EqNumericField {
    FREQUENCY, GAIN, Q_FACTOR
}

@Composable
fun EqScreen(
    bands: List<EqBandState>,
    spectrumMagnitudes: List<Float>,
    outputLevel: Float,
    isPoweredOn: Boolean,
    onUpdateBand: (EqBandState) -> Unit,
    onResetFlat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRrPalette.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    val statusMotion = rememberInfiniteTransition(label = "rtaStatusMotion")
    val statusPulse by statusMotion.animateFloat(
        initialValue = 0.58f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(720), repeatMode = RepeatMode.Reverse),
        label = "rtaStatusPulse"
    )
    val statusHue by statusMotion.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(5200), repeatMode = RepeatMode.Restart),
        label = "rtaStatusHue"
    )
    val activeStatusColor = Color.hsv((statusHue + 156f) % 360f, 0.78f, 1f)
    var selectedBandIndex by rememberSaveable { mutableIntStateOf(15) }
    val selectedBand = bands.getOrElse(selectedBandIndex) { bands.first() }
    val faderListState = rememberLazyListState()
    var activeNumericEdit by remember { mutableStateOf<EqNumericField?>(null) }

    LaunchedEffect(selectedBandIndex) {
        val targetScroll = (selectedBandIndex - 2).coerceIn(0, 30)
        faderListState.animateScrollToItem(targetScroll)
    }

    Column(
        modifier = modifier
            .then(
                if (isLandscape) {
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                } else {
                    Modifier.fillMaxSize()
                }
            )
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .prismaticMenuMotion(intensity = 0.22f),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Spectrum & Interactive Response Curve Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(palette.panel, palette.card, palette.panel)))
                .studioRackChrome(palette.accentPrimary)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val statusColor = if (isPoweredOn) activeStatusColor else palette.textMuted
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                            .graphicsLayer {
                                val scale = if (isPoweredOn) 0.82f + statusPulse * 0.36f else 1f
                                scaleX = scale
                                scaleY = scale
                                alpha = if (isPoweredOn) 0.66f + statusPulse * 0.34f else 0.6f
                            }
                    )
                    Text(
                        text = if (isPoweredOn) "RTA & EQ CURVE • ACTIVE" else "RTA & EQ CURVE • BYPASS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isPoweredOn) activeStatusColor else palette.textMuted,
                        letterSpacing = 0.6.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "OUT",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textMuted
                    )
                    CompactStereoLevelMeter(level = outputLevel)
                }
            }

            EqCurveCanvas(
                bands = bands,
                selectedBandIndex = selectedBandIndex,
                spectrumMagnitudes = spectrumMagnitudes,
                isPoweredOn = isPoweredOn,
                onSelectBand = { selectedBandIndex = it },
                onUpdateBand = onUpdateBand
            )
        }

        // Selected Band Parametric Inspector Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(palette.panel, palette.card, palette.panel)))
                .studioRackChrome(palette.accentSecondary)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.accentSecondary.copy(alpha = 0.18f))
                            .border(1.dp, palette.accentSecondary.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "B${selectedBand.index + 1}",
                            style = TabularNumStyle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.accentSecondary
                        )
                    }

                    // Frequency editable pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.recessed)
                            .border(1.dp, palette.borderSubtle, RoundedCornerShape(8.dp))
                            .clickable { activeNumericEdit = EqNumericField.FREQUENCY }
                            .padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = "${Iso31Bands.formatFreq(selectedBand.frequency)} Hz",
                            style = TabularNumStyle,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Ketik Frekuensi",
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(11.dp)
                        )
                    }

                    // Gain editable pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.recessed)
                            .border(
                                1.dp,
                                if (abs(selectedBand.gainDb) > 0.1f) palette.accentPrimary.copy(alpha = 0.5f)
                                else palette.borderSubtle,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { activeNumericEdit = EqNumericField.GAIN }
                            .padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%+.1f dB", selectedBand.gainDb),
                            style = TabularNumStyle,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (abs(selectedBand.gainDb) > 0.1f) palette.accentPrimary else palette.textSecondary,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Ketik Gain",
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val isoFreq = Iso31Bands.FREQUENCIES.getOrElse(selectedBand.index) { selectedBand.frequency }
                            onUpdateBand(selectedBand.copy(gainDb = 0f, qFactor = 1.41f, frequency = isoFreq))
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset Band",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Switch(
                        checked = selectedBand.enabled,
                        onCheckedChange = { onUpdateBand(selectedBand.copy(enabled = it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accentPrimary,
                            uncheckedThumbColor = palette.textSecondary,
                            uncheckedTrackColor = palette.card
                        )
                    )
                }
            }

            // 5-column FilterType Selector (no horizontal scroll needed)
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterType.entries.forEach { type ->
                    val isSelected = selectedBand.filterType == type
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isSelected) palette.accentPrimary.copy(alpha = 0.20f)
                                else palette.card
                            )
                            .border(
                                1.dp,
                                if (isSelected) palette.accentPrimary else palette.borderSubtle,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onUpdateBand(selectedBand.copy(filterType = type)) }
                            .padding(horizontal = 2.dp)
                    ) {
                        Text(
                            text = type.shortLabel,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (isSelected) palette.accentPrimary else palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }

            // Gain & Q-Factor Fine Sliders
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { activeNumericEdit = EqNumericField.GAIN }
                            .padding(horizontal = 2.dp, vertical = 1.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("GAIN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
                        Text(
                            String.format(Locale.US, "%+.1f dB", selectedBand.gainDb),
                            style = TabularNumStyle,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accentPrimary
                        )
                    }
                    Slider(
                        value = selectedBand.gainDb,
                        onValueChange = { onUpdateBand(selectedBand.copy(gainDb = it)) },
                        valueRange = -24f..24f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accentPrimary,
                            activeTrackColor = palette.accentPrimary,
                            inactiveTrackColor = palette.border
                        ),
                        modifier = Modifier.height(28.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { activeNumericEdit = EqNumericField.Q_FACTOR }
                            .padding(horizontal = 2.dp, vertical = 1.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Q-FACTOR", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
                        Text(
                            String.format(Locale.US, "%.2f", selectedBand.qFactor),
                            style = TabularNumStyle,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accentSecondary
                        )
                    }
                    Slider(
                        value = selectedBand.qFactor,
                        onValueChange = { onUpdateBand(selectedBand.copy(qFactor = it)) },
                        valueRange = 0.1f..10.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accentSecondary,
                            activeTrackColor = palette.accentSecondary,
                            inactiveTrackColor = palette.border
                        ),
                        modifier = Modifier.height(28.dp)
                    )
                }
            }
        }

        // 31-Band Graphic Faders Card (48dp touch width per column!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isLandscape) Modifier.height(240.dp) else Modifier.weight(1f))
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(palette.panel, palette.card, palette.panel)))
                .studioRackChrome(palette.accentTertiary)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "31-BAND GRAPHIC EQ (±24 dB)",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textSecondary,
                    letterSpacing = 0.5.sp
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(palette.card)
                        .border(1.dp, palette.accentPrimary.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                        .clickable { onResetFlat() }
                        .padding(horizontal = 10.dp)
                ) {
                    Text(
                        text = "RESET FLAT",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.accentPrimary
                    )
                }
            }

            LazyRow(
                state = faderListState,
                contentPadding = PaddingValues(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(bands, key = { it.index }) { band ->
                    val isSelected = band.index == selectedBandIndex
                    val isBoostedOrCut = abs(band.gainDb) > 0.15f

                    Column(
                        modifier = Modifier
                            .width(48.dp)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) palette.card else palette.recessed)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) palette.accentSecondary else palette.borderSubtle,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedBandIndex = band.index }
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (abs(band.gainDb) < 0.05f) "0.0" else String.format(Locale.US, "%+.1f", band.gainDb),
                            style = TabularNumStyle,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isSelected -> palette.accentSecondary
                                isBoostedOrCut -> palette.accentPrimary
                                else -> palette.textMuted
                            },
                            maxLines = 1
                        )

                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val sliderLength = maxHeight.coerceIn(88.dp, 220.dp)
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
                                    inactiveTrackColor = palette.border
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
                                    .width(sliderLength)
                                    .height(36.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        !band.enabled -> palette.border
                                        isSelected -> palette.accentSecondary
                                        isBoostedOrCut -> palette.accentPrimary
                                        else -> palette.textMuted.copy(alpha = 0.5f)
                                    }
                                )
                        )

                        Text(
                            text = Iso31Bands.formatFreq(band.frequency),
                            style = TabularNumStyle,
                            fontSize = 10.sp,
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

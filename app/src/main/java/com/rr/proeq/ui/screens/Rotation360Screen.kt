package com.rr.proeq.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.proeq.model.Rotation360State
import com.rr.proeq.model.RotationDirection
import com.rr.proeq.ui.components.prismaticMenuMotion
import com.rr.proeq.ui.components.studioRackChrome
import com.rr.proeq.ui.components.StudioKnob
import com.rr.proeq.ui.theme.LocalRrPalette
import com.rr.proeq.ui.theme.TabularNumStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun Rotation360Screen(
    rotation360: Rotation360State,
    currentAngleDeg: Float,
    currentPanBalance: Float,
    isPoweredOn: Boolean,
    onUpdateRotation360: (Rotation360State) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRrPalette.current
    val isActive = isPoweredOn && rotation360.enabled
    val spatialAccent = palette.accentSpatial
    val headerAccent = if (isActive) spatialAccent else palette.accentPrimary

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .prismaticMenuMotion(intensity = 0.28f),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Main Radar & Switch Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(palette.panel, palette.card, palette.panel)))
                .studioRackChrome(headerAccent)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(headerAccent.copy(alpha = 0.16f))
                            .border(1.dp, headerAccent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = "360 Audio",
                            tint = headerAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "AUTO 360° 3D AUDIO",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isActive) spatialAccent else palette.textPrimary,
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = if (isActive) "Orbit spasial aktif secara real-time"
                            else "Aktifkan untuk memutar panggung suara 360°",
                            fontSize = 10.5.sp,
                            color = if (isActive) palette.accentTertiary else palette.textSecondary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (rotation360.enabled) "ON" else "OFF",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (rotation360.enabled) palette.accentTertiary else palette.textMuted
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = rotation360.enabled,
                        onCheckedChange = { onUpdateRotation360(rotation360.copy(enabled = it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = spatialAccent,
                            uncheckedThumbColor = palette.textSecondary,
                            uncheckedTrackColor = palette.card
                        )
                    )
                }
            }

            // Live 360° Orbit Radar Canvas
            Rotation360RadarCanvas(
                angleDeg = currentAngleDeg,
                depthPercent = rotation360.depthPercent,
                surroundWidthPercent = rotation360.surroundWidthPercent,
                panBalance = currentPanBalance,
                isActive = isActive
            )

            // 3 Telemetry Readout Tiles (tabular numbers)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryTile(
                    label = "SUDUT",
                    value = "${((currentAngleDeg % 360f) + 360f).toInt() % 360}°",
                    accent = if (isActive) spatialAccent else palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                TelemetryTile(
                    label = "ZONA",
                    value = formatZoneLabel(currentAngleDeg),
                    accent = if (isActive) palette.accentPrimary else palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                TelemetryTile(
                    label = "BALANCE",
                    value = formatBalanceLabel(currentPanBalance),
                    accent = if (isActive) palette.accentTertiary else palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Direction Selector (44dp tall touch targets)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "ARAH ROTASI",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textSecondary,
                    letterSpacing = 0.6.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RotationDirection.entries.forEach { dir ->
                        val isSelected = rotation360.direction == dir
                        val displayLabel = when (dir) {
                            RotationDirection.CLOCKWISE -> "Clockwise"
                            RotationDirection.COUNTER_CLOCKWISE -> "Counter-CW"
                            RotationDirection.PING_PONG -> "Ping-Pong"
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) spatialAccent.copy(alpha = 0.22f) else palette.card
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) spatialAccent else palette.borderSubtle,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    onUpdateRotation360(rotation360.copy(direction = dir))
                                }
                                .padding(horizontal = 4.dp)
                        ) {
                            Text(
                                text = displayLabel,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isSelected) palette.textPrimary else palette.textSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Spatial Parameters Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(palette.panel, palette.card, palette.panel)))
                .studioRackChrome(spatialAccent)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column {
                Text(
                    text = "PARAMETER ORBIT & RUANG",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.accentPrimary,
                    letterSpacing = 0.6.sp
                )
                Text(
                    text = "Ketuk nilai untuk input presisi • 2× tap reset",
                    fontSize = 10.5.sp,
                    color = palette.textSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StudioKnob(
                    label = "Speed",
                    value = rotation360.speedHz,
                    valueRange = 0.05f..2.00f,
                    defaultValue = 0.25f,
                    unitLabel = "Hz",
                    valueFormatter = { String.format(Locale.US, "%.2f Hz", it) },
                    onValueChange = { onUpdateRotation360(rotation360.copy(speedHz = it)) },
                    accentColor = spatialAccent,
                    knobSize = 72.dp,
                    modifier = Modifier.weight(1f)
                )

                StudioKnob(
                    label = "Depth",
                    value = rotation360.depthPercent,
                    valueRange = 0f..100f,
                    defaultValue = 75f,
                    unitLabel = "%",
                    valueFormatter = { "${it.toInt()}%" },
                    onValueChange = { onUpdateRotation360(rotation360.copy(depthPercent = it)) },
                    accentColor = palette.accentPrimary,
                    knobSize = 72.dp,
                    modifier = Modifier.weight(1f)
                )

                StudioKnob(
                    label = "360° Width",
                    value = rotation360.surroundWidthPercent,
                    valueRange = 0f..100f,
                    defaultValue = 65f,
                    unitLabel = "%",
                    valueFormatter = { "${it.toInt()}%" },
                    onValueChange = { onUpdateRotation360(rotation360.copy(surroundWidthPercent = it)) },
                    accentColor = palette.accentTertiary,
                    knobSize = 72.dp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TelemetryTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalRrPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.recessed)
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textMuted,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = TabularNumStyle,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun Rotation360RadarCanvas(
    angleDeg: Float,
    depthPercent: Float,
    surroundWidthPercent: Float,
    panBalance: Float,
    isActive: Boolean
) {
    val palette = LocalRrPalette.current
    val spatialAccent = palette.accentSpatial

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.recessed)
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maxR = (size.minDimension / 2f) - 20.dp.toPx()
                val primaryGlow = if (isActive) spatialAccent else palette.textMuted.copy(alpha = 0.6f)
                val secondaryGlow = if (isActive) palette.accentPrimary else palette.textMuted.copy(alpha = 0.45f)

                val widthRatio = (surroundWidthPercent.coerceIn(0f, 100f)) / 100f
                if (widthRatio > 0.02f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                secondaryGlow.copy(alpha = if (isActive) 0.18f * widthRatio else 0.05f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = maxR * (0.4f + 0.6f * widthRatio)
                        ),
                        radius = maxR * (0.4f + 0.6f * widthRatio),
                        center = center
                    )
                }

                // Concentric rings
                listOf(0.35f, 0.68f, 1.0f).forEach { factor ->
                    drawCircle(
                        color = palette.gridLine,
                        radius = maxR * factor,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                // Crosshair axes
                drawLine(
                    color = palette.gridLine,
                    start = Offset(center.x - maxR, center.y),
                    end = Offset(center.x + maxR, center.y),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = palette.gridLine,
                    start = Offset(center.x, center.y - maxR),
                    end = Offset(center.x, center.y + maxR),
                    strokeWidth = 1.dp.toPx()
                )

                // Orbit dashed ring
                val depthRatio = (depthPercent.coerceIn(0f, 100f)) / 100f
                val orbitR = maxR * depthRatio
                if (orbitR > 4.dp.toPx()) {
                    drawCircle(
                        color = primaryGlow.copy(alpha = 0.55f),
                        radius = orbitR,
                        center = center,
                        style = Stroke(
                            width = 1.6.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    )
                }

                // Listener head
                val headR = 14.dp.toPx()
                drawCircle(
                    color = secondaryGlow,
                    radius = 4.dp.toPx(),
                    center = Offset(center.x - headR - 2.dp.toPx(), center.y)
                )
                drawCircle(
                    color = secondaryGlow,
                    radius = 4.dp.toPx(),
                    center = Offset(center.x + headR + 2.dp.toPx(), center.y)
                )
                drawCircle(color = palette.card, radius = headR, center = center)
                drawCircle(
                    color = palette.textSecondary,
                    radius = headR,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawLine(
                    color = palette.accentSecondary,
                    start = Offset(center.x, center.y - headR),
                    end = Offset(center.x, center.y - headR - 5.dp.toPx()),
                    strokeWidth = 2.5.dp.toPx()
                )

                // Moving sound source orb
                val rad = Math.toRadians(angleDeg.toDouble())
                val orbPos = Offset(
                    center.x + (sin(rad) * orbitR).toFloat(),
                    center.y - (cos(rad) * orbitR).toFloat()
                )

                drawLine(
                    color = primaryGlow.copy(alpha = if (isActive) 0.65f else 0.25f),
                    start = center,
                    end = orbPos,
                    strokeWidth = 2.dp.toPx()
                )
                drawCircle(
                    color = primaryGlow.copy(alpha = if (isActive) 0.30f else 0.12f),
                    radius = 16.dp.toPx(),
                    center = orbPos
                )
                drawCircle(
                    color = if (isActive) palette.accentPrimary else palette.textMuted,
                    radius = 7.dp.toPx(),
                    center = orbPos
                )
            }

            Text(
                text = "FRONT",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.accentSecondary,
                modifier = Modifier.align(Alignment.TopCenter)
            )
            Text(
                text = "REAR",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textSecondary,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
            Text(
                text = "L",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.accentPrimary,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
            )
            Text(
                text = "R",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.accentPrimary,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
            )
        }

        // L/R Azimuth Balance Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "L",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.accentPrimary
            )
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.gridLine)
            ) {
                val midX = size.width / 2f
                drawLine(
                    color = palette.zeroLine,
                    start = Offset(midX, 0f),
                    end = Offset(midX, size.height),
                    strokeWidth = 1.5.dp.toPx()
                )
                val barSpan = (size.width / 2f) * panBalance.coerceIn(-1f, 1f)
                val left = if (barSpan >= 0f) midX else midX + barSpan
                val width = abs(barSpan).coerceAtLeast(4.dp.toPx())
                drawRect(
                    color = if (isActive) spatialAccent else palette.textMuted,
                    topLeft = Offset(if (barSpan == 0f) midX - 2.dp.toPx() else left, 0f),
                    size = Size(width, size.height)
                )
            }
            Text(
                text = "R",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.accentPrimary
            )
        }
    }
}

private fun formatZoneLabel(angleDeg: Float): String {
    val a = ((angleDeg % 360f) + 360f) % 360f
    return when {
        a < 22.5f || a >= 337.5f -> "Front"
        a < 67.5f -> "Front-R"
        a < 112.5f -> "Right"
        a < 157.5f -> "Rear-R"
        a < 202.5f -> "Rear"
        a < 247.5f -> "Rear-L"
        a < 292.5f -> "Left"
        else -> "Front-L"
    }
}

private fun formatBalanceLabel(pan: Float): String {
    val pct = (abs(pan.coerceIn(-1f, 1f)) * 100f).toInt()
    return when {
        pan < -0.05f -> "L $pct%"
        pan > 0.05f -> "R $pct%"
        else -> "Center"
    }
}

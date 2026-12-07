package com.rr.proeq.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.rr.proeq.model.EqBandState
import com.rr.proeq.model.Iso31Bands
import com.rr.proeq.ui.theme.StudioAmber
import com.rr.proeq.ui.theme.StudioBorderDark
import com.rr.proeq.ui.theme.StudioCyan
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow

@Composable
fun EqCurveCanvas(
    bands: List<EqBandState>,
    selectedBandIndex: Int,
    spectrumMagnitudes: List<Float>,
    isPoweredOn: Boolean,
    onSelectBand: (Int) -> Unit,
    onUpdateBand: (EqBandState) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentBands by rememberUpdatedState(bands)
    val currentSelected by rememberUpdatedState(selectedBandIndex)
    val currentOnSelect by rememberUpdatedState(onSelectBand)
    val currentOnUpdate by rememberUpdatedState(onUpdateBand)
    var draggingBandIndex by remember { mutableIntStateOf(-1) }

    val minLog = ln(20.0).toFloat()
    val maxLog = ln(20000.0).toFloat()

    fun freqToX(freq: Float, width: Float): Float {
        val ratio = (ln(freq.coerceIn(20f, 20000f).toDouble()).toFloat() - minLog) / (maxLog - minLog)
        return ratio * width
    }

    fun xToFreq(x: Float, width: Float): Float {
        val ratio = (x / width).coerceIn(0f, 1f)
        val logVal = minLog + ratio * (maxLog - minLog)
        return kotlin.math.exp(logVal.toDouble()).toFloat().coerceIn(20f, 20000f)
    }

    fun gainToY(gainDb: Float, height: Float): Float {
        val normalized = (gainDb.coerceIn(-24f, 24f) + 24f) / 48f
        return height * (1f - normalized)
    }

    fun yToGain(y: Float, height: Float): Float {
        val normalized = 1f - (y / height).coerceIn(0f, 1f)
        return (-24f + normalized * 48f).coerceIn(-24f, 24f)
    }

    val curveColor = if (isPoweredOn) StudioCyan else Color(0xFF475569)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(215.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(colors = listOf(Color(0xFF14181E), Color(0xFF0A0C0F))))
            .border(1.5.dp, Color(0xFF3E4652), RoundedCornerShape(12.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { tapOffset ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        var nearestIdx = currentSelected
                        var bestDist = Float.MAX_VALUE
                        currentBands.forEachIndexed { idx, band ->
                            val bx = freqToX(band.frequency, w)
                            val by = gainToY(band.gainDb, h)
                            val dist = hypot(tapOffset.x - bx, tapOffset.y - by)
                            if (dist < bestDist) {
                                bestDist = dist
                                nearestIdx = idx
                            }
                        }
                        currentOnSelect(nearestIdx)
                    },
                    onDoubleTap = {
                        val band = currentBands.getOrNull(currentSelected) ?: return@detectTapGestures
                        val isoFreq = Iso31Bands.FREQUENCIES.getOrElse(band.index) { band.frequency }
                        currentOnUpdate(band.copy(gainDb = 0f, frequency = isoFreq))
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        var nearestIdx = -1
                        var bestDist = 48.dp.toPx()
                        currentBands.forEachIndexed { idx, band ->
                            val bx = freqToX(band.frequency, w)
                            val by = gainToY(band.gainDb, h)
                            val dist = hypot(startOffset.x - bx, startOffset.y - by)
                            if (dist < bestDist) {
                                bestDist = dist
                                nearestIdx = idx
                            }
                        }
                        draggingBandIndex = if (nearestIdx != -1) nearestIdx else currentSelected
                        currentOnSelect(draggingBandIndex)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val idx = draggingBandIndex
                        val band = currentBands.getOrNull(idx) ?: return@detectDragGestures
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val newFreq = xToFreq(change.position.x, w)
                        val newGain = yToGain(change.position.y, h)
                        currentOnUpdate(band.copy(frequency = newFreq, gainDb = newGain))
                    },
                    onDragEnd = { draggingBandIndex = -1 },
                    onDragCancel = { draggingBandIndex = -1 }
                )
            }
    ) {
        val w = size.width
        val h = size.height
        val zeroY = h / 2f

        val gridFreqs = listOf(30f, 50f, 100f, 200f, 500f, 1000f, 2000f, 5000f, 10000f, 16000f)
        for (gf in gridFreqs) {
            val gx = freqToX(gf, w)
            drawLine(
                color = Color(0xFF1A1F27),
                start = Offset(gx, 0f),
                end = Offset(gx, h),
                strokeWidth = 1.dp.toPx()
            )
        }

        for (db in listOf(12f, 0f, -12f)) {
            val gy = gainToY(db, h)
            drawLine(
                color = if (db == 0f) Color(0xFF334155) else Color(0xFF1A1F27),
                start = Offset(0f, gy),
                end = Offset(w, gy),
                strokeWidth = if (db == 0f) 1.3.dp.toPx() else 1.dp.toPx()
            )
        }

        val barWidth = (w / 31f) * 0.72f
        Iso31Bands.FREQUENCIES.forEachIndexed { idx, freq ->
            val mag = spectrumMagnitudes.getOrElse(idx) { 0f }.coerceIn(0f, 1f)
            if (mag > 0.01f) {
                val bx = freqToX(freq, w) - barWidth / 2f
                val barHeight = mag * h * 0.88f
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            curveColor.copy(alpha = 0.28f),
                            curveColor.copy(alpha = 0.04f)
                        ),
                        startY = h - barHeight,
                        endY = h
                    ),
                    topLeft = Offset(bx.coerceIn(0f, w - barWidth), h - barHeight),
                    size = Size(barWidth, barHeight)
                )
            }
        }

        val steps = 160
        val curvePath = Path()
        val fillPath = Path()

        for (step in 0..steps) {
            val ratio = step.toFloat() / steps.toFloat()
            val x = ratio * w
            val freq = (20.0 * (1000.0).pow(ratio.toDouble())).toFloat()
            val gain = Iso31Bands.computeCompositeGain(freq, currentBands)
            val y = gainToY(gain, h)

            if (step == 0) {
                curvePath.moveTo(x, y)
                fillPath.moveTo(x, zeroY)
                fillPath.lineTo(x, y)
            } else {
                curvePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, zeroY)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    curveColor.copy(alpha = 0.25f),
                    curveColor.copy(alpha = 0.03f),
                    curveColor.copy(alpha = 0.25f)
                )
            )
        )

        drawPath(
            path = curvePath,
            color = curveColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )

        currentBands.forEachIndexed { idx, band ->
            val bx = freqToX(band.frequency, w)
            val by = gainToY(band.gainDb, h)
            val isSelected = idx == currentSelected
            val isModified = kotlin.math.abs(band.gainDb) > 0.15f

            if (isSelected) {
                drawLine(
                    color = StudioAmber.copy(alpha = 0.45f),
                    start = Offset(bx, 0f),
                    end = Offset(bx, h),
                    strokeWidth = 1.dp.toPx()
                )
                drawCircle(
                    color = StudioAmber.copy(alpha = 0.25f),
                    radius = 14.dp.toPx(),
                    center = Offset(bx, by)
                )
                drawCircle(
                    color = StudioAmber,
                    radius = 6.5.dp.toPx(),
                    center = Offset(bx, by)
                )
            } else if (isModified) {
                drawCircle(
                    color = if (band.enabled) curveColor else Color(0xFF475569),
                    radius = 4.dp.toPx(),
                    center = Offset(bx, by)
                )
            } else {
                drawCircle(
                    color = Color(0xFF475569),
                    radius = 2.3.dp.toPx(),
                    center = Offset(bx, by)
                )
            }
        }
    }
}
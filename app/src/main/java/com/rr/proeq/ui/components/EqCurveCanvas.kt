package com.rr.proeq.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.proeq.model.EqBandState
import com.rr.proeq.model.Iso31Bands
import com.rr.proeq.ui.theme.LocalRrPalette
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
    val palette = LocalRrPalette.current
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

    val curveColor = if (isPoweredOn) palette.accentPrimary else palette.textMuted.copy(alpha = 0.5f)
    val motion = rememberInfiniteTransition(label = "rtaNeonMotion")
    val scanPhase by motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rtaCurveScan"
    )
    val hueShift by motion.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rtaHueShift"
    )
    val neonStops = listOf(
        Color.hsv((hueShift + 178f) % 360f, 0.82f, 1f),
        Color.hsv((hueShift + 218f) % 360f, 0.84f, 1f),
        Color.hsv((hueShift + 272f) % 360f, 0.82f, 1f),
        Color.hsv((hueShift + 320f) % 360f, 0.78f, 1f),
        Color.hsv((hueShift + 28f) % 360f, 0.84f, 1f),
        Color.hsv((hueShift + 92f) % 360f, 0.72f, 1f)
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(188.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.recessed, palette.chassis)
                )
            )
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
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

        val labelPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = 9.5.sp.toPx()
            color = palette.textMuted.toArgb()
        }

        // Frequency vertical grid
        val gridFreqs = listOf(
            50f to "50",
            100f to "100",
            250f to "250",
            500f to "500",
            1000f to "1k",
            2500f to "2.5k",
            5000f to "5k",
            10000f to "10k"
        )
        for ((gf, label) in gridFreqs) {
            val gx = freqToX(gf, w)
            drawLine(
                color = palette.gridLine,
                start = Offset(gx, 0f),
                end = Offset(gx, h),
                strokeWidth = 1.dp.toPx()
            )
            drawContext.canvas.nativeCanvas.drawText(label, gx + 2.dp.toPx(), h - 4.dp.toPx(), labelPaint)
        }

        // Gain horizontal grid (+12, 0, -12)
        for (db in listOf(12f, 0f, -12f)) {
            val gy = gainToY(db, h)
            drawLine(
                color = if (db == 0f) palette.zeroLine else palette.gridLine,
                start = Offset(0f, gy),
                end = Offset(w, gy),
                strokeWidth = if (db == 0f) 1.3.dp.toPx() else 1.dp.toPx()
            )
            val txt = when {
                db > 0f -> "+${db.toInt()}"
                db < 0f -> "${db.toInt()}"
                else -> "0 dB"
            }
            drawContext.canvas.nativeCanvas.drawText(txt, 5.dp.toPx(), gy - 3.dp.toPx(), labelPaint)
        }

        // Live spectrum analyzer bars
        val barWidth = (w / 31f) * 0.72f
        Iso31Bands.FREQUENCIES.forEachIndexed { idx, freq ->
            val mag = spectrumMagnitudes.getOrElse(idx) { 0f }.coerceIn(0f, 1f)
            if (mag > 0.01f) {
                val bx = freqToX(freq, w) - barWidth / 2f
                val barHeight = mag * h * 0.86f
                val bandColor = if (isPoweredOn) {
                    Color.hsv((hueShift + idx * (360f / 31f)) % 360f, 0.82f, 1f)
                } else curveColor
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            bandColor.copy(alpha = if (isPoweredOn) 0.82f else 0.28f),
                            bandColor.copy(alpha = 0.04f)
                        ),
                        startY = h - barHeight,
                        endY = h
                    ),
                    topLeft = Offset(bx.coerceIn(0f, w - barWidth), h - barHeight),
                    size = Size(barWidth, barHeight)
                )
                if (isPoweredOn && barHeight > 3.dp.toPx()) {
                    drawLine(
                        color = bandColor.copy(alpha = 0.9f),
                        start = Offset(bx.coerceIn(0f, w - barWidth), h - barHeight),
                        end = Offset((bx + barWidth).coerceIn(barWidth, w), h - barHeight),
                        strokeWidth = 1.7.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // Composite EQ response curve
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
                    curveColor.copy(alpha = 0.22f),
                    curveColor.copy(alpha = 0.02f),
                    curveColor.copy(alpha = 0.22f)
                )
            )
        )

        if (isPoweredOn) {
            val movingBrush = Brush.horizontalGradient(
                colors = neonStops,
                startX = (scanPhase - 1f) * w,
                endX = (scanPhase + 1f) * w
            )
            val glowBrush = Brush.horizontalGradient(
                colors = neonStops.map { it.copy(alpha = 0.28f) },
                startX = (scanPhase - 1f) * w,
                endX = (scanPhase + 1f) * w
            )
            drawPath(
                path = curvePath,
                brush = glowBrush,
                style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = curvePath,
                brush = movingBrush,
                style = Stroke(width = 3.4.dp.toPx(), cap = StrokeCap.Round)
            )

            // A luminous scan point travels along the EQ response without changing DSP values.
            val scanX = scanPhase * w
            val scanRatio = scanPhase.coerceIn(0f, 1f)
            val scanFreq = (20.0 * 1000.0.pow(scanRatio.toDouble())).toFloat()
            val scanY = gainToY(Iso31Bands.computeCompositeGain(scanFreq, currentBands), h)
            val scanCenter = Offset(scanX, scanY)
            val scanColor = Color.hsv((hueShift + 245f) % 360f, 0.7f, 1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.72f), scanColor.copy(alpha = 0.44f), Color.Transparent),
                    center = scanCenter,
                    radius = 16.dp.toPx()
                ),
                radius = 16.dp.toPx(),
                center = scanCenter
            )
            drawCircle(color = Color.White.copy(alpha = 0.92f), radius = 2.4.dp.toPx(), center = scanCenter)
        } else {
            drawPath(
                path = curvePath,
                color = curveColor,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Band handles
        currentBands.forEachIndexed { idx, band ->
            val bx = freqToX(band.frequency, w)
            val by = gainToY(band.gainDb, h)
            val isSelected = idx == currentSelected
            val isModified = kotlin.math.abs(band.gainDb) > 0.15f

            if (isSelected) {
                drawLine(
                    color = palette.accentSecondary.copy(alpha = 0.42f),
                    start = Offset(bx, 0f),
                    end = Offset(bx, h),
                    strokeWidth = 1.dp.toPx()
                )
                drawCircle(
                    color = palette.accentSecondary.copy(alpha = 0.24f),
                    radius = 15.dp.toPx(),
                    center = Offset(bx, by)
                )
                drawCircle(
                    color = palette.accentSecondary,
                    radius = 7.dp.toPx(),
                    center = Offset(bx, by)
                )
                drawCircle(
                    color = palette.chassis,
                    radius = 2.5.dp.toPx(),
                    center = Offset(bx, by)
                )
            } else if (isModified) {
                drawCircle(
                    color = if (band.enabled) curveColor else palette.textMuted.copy(alpha = 0.5f),
                    radius = 4.2.dp.toPx(),
                    center = Offset(bx, by)
                )
            } else {
                drawCircle(
                    color = palette.textMuted.copy(alpha = 0.45f),
                    radius = 2.2.dp.toPx(),
                    center = Offset(bx, by)
                )
            }
        }
    }
}

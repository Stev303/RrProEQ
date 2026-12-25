package com.rr.proeq.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.proeq.model.CompressorState
import com.rr.proeq.ui.theme.LocalRrPalette
import com.rr.proeq.ui.theme.TabularNumStyle
import java.util.Locale

@Composable
fun CompressorCurveAndMeter(
    compressor: CompressorState,
    gainReductionDb: Float,
    isPoweredOn: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalRrPalette.current
    val activeColor = if (isPoweredOn && compressor.enabled) palette.accentSecondary else palette.textMuted.copy(alpha = 0.55f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(152.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.recessed)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            val w = size.width
            val h = size.height

            for (i in 1..3) {
                val gx = (w / 4f) * i
                val gy = (h / 4f) * i
                drawLine(palette.gridLine, Offset(gx, 0f), Offset(gx, h), 1.dp.toPx())
                drawLine(palette.gridLine, Offset(0f, gy), Offset(w, gy), 1.dp.toPx())
            }

            // Unity 1:1 line
            drawLine(
                color = palette.zeroLine,
                start = Offset(0f, h),
                end = Offset(w, 0f),
                strokeWidth = 1.1.dp.toPx()
            )

            // Soft-knee transfer curve
            val path = Path()
            val fillPath = Path()
            val steps = 72
            val knee = compressor.kneeDb.coerceIn(0f, 24f)
            val ratio = compressor.ratio.coerceAtLeast(1f)
            val thresh = compressor.thresholdDb

            for (s in 0..steps) {
                val inDb = -60f + (s.toFloat() / steps) * 60f
                val outDb = if (!compressor.enabled) {
                    inDb
                } else if (knee > 0.1f && inDb > thresh - knee / 2f && inDb < thresh + knee / 2f) {
                    val delta = inDb - thresh + knee / 2f
                    inDb + ((1f / ratio) - 1f) * (delta * delta) / (2f * knee)
                } else {
                    val over = inDb - thresh
                    if (over <= 0f) inDb else thresh + (over / ratio)
                }

                val x = ((inDb + 60f) / 60f).coerceIn(0f, 1f) * w
                val y = (1f - ((outDb + 60f) / 60f).coerceIn(0f, 1f)) * h
                if (s == 0) {
                    path.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    path.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, h)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        activeColor.copy(alpha = 0.20f),
                        Color.Transparent
                    )
                )
            )
            drawPath(
                path = path,
                color = activeColor,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // Threshold handle
            val threshNorm = ((thresh + 60f) / 60f).coerceIn(0f, 1f)
            val handleCenter = Offset(threshNorm * w, (1f - threshNorm) * h)
            drawCircle(color = activeColor.copy(alpha = 0.24f), radius = 10.dp.toPx(), center = handleCenter)
            drawCircle(color = activeColor, radius = 4.5.dp.toPx(), center = handleCenter)

            // Subtle axis labels
            val labelPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = 9.5.sp.toPx()
                color = palette.textMuted.toArgb()
            }
            drawContext.canvas.nativeCanvas.drawText("0 dB", 2.dp.toPx(), 10.dp.toPx(), labelPaint)
            drawContext.canvas.nativeCanvas.drawText("-30", w * 0.46f, h - 2.dp.toPx(), labelPaint)
            drawContext.canvas.nativeCanvas.drawText("IN →", w - 26.dp.toPx(), h - 2.dp.toPx(), labelPaint)
        }

        Column(
            modifier = Modifier
                .width(64.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "GR METER",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textSecondary,
                letterSpacing = 0.3.sp
            )

            Canvas(
                modifier = Modifier
                    .width(24.dp)
                    .weight(1f)
                    .padding(vertical = 5.dp)
            ) {
                val segments = 14
                val gap = 2.2.dp.toPx()
                val segHeight = (size.height - gap * (segments - 1)) / segments
                val grNorm = (gainReductionDb / 24f).coerceIn(0f, 1f)
                val litCount = (grNorm * segments).toInt()

                for (i in 0 until segments) {
                    val topY = i * (segHeight + gap)
                    val isLit = i < litCount
                    val color = when {
                        !isLit -> palette.gridLine
                        i >= 10 -> palette.meterHigh
                        else -> palette.accentSecondary
                    }
                    drawRect(
                        color = color,
                        topLeft = Offset(0f, topY),
                        size = Size(size.width, segHeight)
                    )
                }
            }

            Text(
                text = String.format(Locale.US, "-%.1f dB", gainReductionDb),
                style = TabularNumStyle,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (gainReductionDb > 0.2f) palette.accentSecondary else palette.textSecondary
            )
        }
    }
}

@Composable
fun CompactStereoLevelMeter(
    level: Float,
    modifier: Modifier = Modifier
) {
    val palette = LocalRrPalette.current
    Canvas(
        modifier = modifier
            .width(68.dp)
            .height(14.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(palette.recessed)
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(4.dp))
            .padding(2.dp)
    ) {
        val barH = (size.height - 2.dp.toPx()) / 2f
        val safeLevel = level.coerceIn(0f, 1f)
        val leftW = safeLevel * size.width
        val rightW = (safeLevel * 0.94f) * size.width

        val meterColor = when {
            safeLevel > 0.88f -> palette.meterHigh
            safeLevel > 0.68f -> palette.meterMid
            else -> palette.meterLow
        }

        drawRect(color = palette.gridLine, topLeft = Offset(0f, 0f), size = Size(size.width, barH))
        drawRect(color = palette.gridLine, topLeft = Offset(0f, barH + 2.dp.toPx()), size = Size(size.width, barH))

        drawRect(color = meterColor, topLeft = Offset(0f, 0f), size = Size(leftW, barH))
        drawRect(color = palette.accentPrimary, topLeft = Offset(0f, barH + 2.dp.toPx()), size = Size(rightW, barH))
    }
}

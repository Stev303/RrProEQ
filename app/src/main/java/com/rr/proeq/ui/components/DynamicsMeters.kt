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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.proeq.model.CompressorState
import com.rr.proeq.ui.theme.StudioAmber
import com.rr.proeq.ui.theme.StudioBorderDark
import com.rr.proeq.ui.theme.StudioCyan
import com.rr.proeq.ui.theme.StudioEmerald
import com.rr.proeq.ui.theme.StudioRed
import com.rr.proeq.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun CompressorCurveAndMeter(
    compressor: CompressorState,
    gainReductionDb: Float,
    isPoweredOn: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(135.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0C0E11))
            .border(1.dp, StudioBorderDark, RoundedCornerShape(10.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                drawLine(Color(0xFF1E242D), Offset(gx, 0f), Offset(gx, h), 1.dp.toPx())
                drawLine(Color(0xFF1E242D), Offset(0f, gy), Offset(w, gy), 1.dp.toPx())
            }

            drawLine(
                color = Color(0xFF334155),
                start = Offset(0f, h),
                end = Offset(w, 0f),
                strokeWidth = 1.dp.toPx()
            )

            val path = Path()
            val steps = 60
            val activeColor = if (isPoweredOn && compressor.enabled) StudioAmber else Color(0xFF475569)

            for (s in 0..steps) {
                val inDb = -60f + (s.toFloat() / steps) * 60f
                val outDb = if (!compressor.enabled) {
                    inDb
                } else {
                    val over = inDb - compressor.thresholdDb
                    if (over <= 0f) inDb
                    else compressor.thresholdDb + (over / compressor.ratio.coerceAtLeast(1f))
                }
                val x = ((inDb + 60f) / 60f).coerceIn(0f, 1f) * w
                val y = (1f - ((outDb + 60f) / 60f).coerceIn(0f, 1f)) * h
                if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }

            drawPath(path = path, color = activeColor, style = Stroke(width = 2.4.dp.toPx()))

            val threshNorm = ((compressor.thresholdDb + 60f) / 60f).coerceIn(0f, 1f)
            drawCircle(
                color = activeColor,
                radius = 4.5.dp.toPx(),
                center = Offset(threshNorm * w, (1f - threshNorm) * h)
            )
        }

        Column(
            modifier = Modifier
                .width(56.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "GR METER",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary
            )

            Canvas(
                modifier = Modifier
                    .width(20.dp)
                    .weight(1f)
                    .padding(vertical = 4.dp)
            ) {
                val segments = 14
                val gap = 2.dp.toPx()
                val segHeight = (size.height - gap * (segments - 1)) / segments
                val grNorm = (gainReductionDb / 24f).coerceIn(0f, 1f)
                val litCount = (grNorm * segments).toInt()

                for (i in 0 until segments) {
                    val topY = i * (segHeight + gap)
                    val isLit = i < litCount
                    val color = when {
                        !isLit -> Color(0xFF1E242D)
                        i >= 10 -> StudioRed
                        else -> StudioAmber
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
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (gainReductionDb > 0.2f) StudioAmber else TextSecondary
            )
        }
    }
}

@Composable
fun CompactStereoLevelMeter(
    level: Float,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .width(44.dp)
            .height(14.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0xFF0C0E11))
            .border(1.dp, StudioBorderDark, RoundedCornerShape(3.dp))
            .padding(2.dp)
    ) {
        val barH = (size.height - 2.dp.toPx()) / 2f
        val leftW = (level.coerceIn(0f, 1f)) * size.width
        val rightW = ((level * 0.94f).coerceIn(0f, 1f)) * size.width

        val meterColor = when {
            level > 0.88f -> StudioRed
            level > 0.68f -> StudioAmber
            else -> StudioEmerald
        }

        drawRect(color = meterColor, topLeft = Offset(0f, 0f), size = Size(leftW, barH))
        drawRect(color = StudioCyan, topLeft = Offset(0f, barH + 2.dp.toPx()), size = Size(rightW, barH))
    }
}

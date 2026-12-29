package com.rr.proeq.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Subtle animated spectrum light along a menu surface edge.
 * It decorates the UI only and never changes layout or DSP values.
 */
@Composable
fun Modifier.prismaticMenuMotion(
    enabled: Boolean = true,
    intensity: Float = 0.28f
): Modifier = composed {
    val motion = rememberInfiniteTransition(label = "prismaticMenuMotion")
    val phase by motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), repeatMode = RepeatMode.Restart),
        label = "prismaticSweep"
    )
    val hue by motion.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(7600, easing = LinearEasing), repeatMode = RepeatMode.Restart),
        label = "prismaticHue"
    )

    drawWithContent {
        drawContent()
        if (!enabled || size.width <= 0f || size.height <= 0f) return@drawWithContent
        val strength = intensity.coerceIn(0.04f, 0.8f)
        val spectrum = listOf(
            Color.hsv((hue + 178f) % 360f, 0.8f, 1f).copy(alpha = strength),
            Color.hsv((hue + 222f) % 360f, 0.78f, 1f).copy(alpha = strength),
            Color.hsv((hue + 278f) % 360f, 0.78f, 1f).copy(alpha = strength),
            Color.hsv((hue + 326f) % 360f, 0.76f, 1f).copy(alpha = strength),
            Color.hsv((hue + 35f) % 360f, 0.8f, 1f).copy(alpha = strength),
            Color.hsv((hue + 95f) % 360f, 0.72f, 1f).copy(alpha = strength)
        )
        val sweep = Brush.horizontalGradient(
            colors = spectrum,
            startX = (phase - 1f) * size.width,
            endX = (phase + 1f) * size.width
        )
        val edge = 1.4.dp.toPx()
        drawLine(sweep, Offset(0f, edge), Offset(size.width, edge), strokeWidth = edge)
        drawLine(sweep, Offset(0f, size.height - edge), Offset(size.width, size.height - edge), strokeWidth = edge * 0.8f)

        val sparkleX = phase * size.width
        val sparkleCenter = Offset(sparkleX, edge)
        val sparkleColor = Color.hsv((hue + 210f) % 360f, 0.55f, 1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = strength * 0.85f), sparkleColor.copy(alpha = strength), Color.Transparent),
                center = sparkleCenter,
                radius = 14.dp.toPx()
            ),
            radius = 14.dp.toPx(),
            center = sparkleCenter
        )
    }
}

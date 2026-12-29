package com.rr.proeq.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Beveled studio-rack trim and corner fasteners for menu panels.
 * Decorative only: no layout, interaction, or DSP state is changed.
 */
fun Modifier.studioRackChrome(
    accent: Color,
    cornerRadius: Dp = 14.dp,
    subtle: Boolean = false
): Modifier = drawWithContent {
    drawContent()
    if (size.width < 48.dp.toPx() || size.height < 48.dp.toPx()) return@drawWithContent

    val width = size.width
    val height = size.height
    val edge = 1.dp.toPx()
    val inset = 9.dp.toPx()
    val fastenerRadius = if (subtle) 2.1.dp.toPx() else 3.2.dp.toPx()
    val glowAlpha = if (subtle) 0.12f else 0.19f
    val trim = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (subtle) 0.13f else 0.2f),
            accent.copy(alpha = glowAlpha),
            Color.Black.copy(alpha = 0.46f)
        )
    )

    drawRoundRect(
        brush = trim,
        topLeft = Offset(edge, edge),
        size = Size(width - edge * 2f, height - edge * 2f),
        cornerRadius = CornerRadius(cornerRadius.toPx()),
        style = Stroke(width = edge)
    )
    drawLine(
        color = Color.White.copy(alpha = if (subtle) 0.08f else 0.13f),
        start = Offset(inset * 2f, edge * 2f),
        end = Offset(width - inset * 2f, edge * 2f),
        strokeWidth = edge
    )
    drawLine(
        brush = Brush.verticalGradient(
            colors = listOf(accent.copy(alpha = glowAlpha), Color.Transparent, accent.copy(alpha = glowAlpha))
        ),
        start = Offset(edge * 2f, inset * 2f),
        end = Offset(edge * 2f, height - inset * 2f),
        strokeWidth = if (subtle) edge else edge * 1.5f
    )

    val fasteners = listOf(
        Offset(inset, inset),
        Offset(width - inset, inset),
        Offset(inset, height - inset),
        Offset(width - inset, height - inset)
    )
    fasteners.forEach { center ->
        drawCircle(Color.Black.copy(alpha = 0.66f), radius = fastenerRadius * 1.65f, center = center)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFE0E4E8), Color(0xFF69727D), Color(0xFF272C32)),
                center = Offset(center.x - fastenerRadius * 0.35f, center.y - fastenerRadius * 0.35f),
                radius = fastenerRadius * 1.8f
            ),
            radius = fastenerRadius,
            center = center
        )
        drawLine(
            color = Color(0xFF20252B),
            start = Offset(center.x - fastenerRadius * 0.55f, center.y + fastenerRadius * 0.15f),
            end = Offset(center.x + fastenerRadius * 0.55f, center.y - fastenerRadius * 0.15f),
            strokeWidth = 0.8.dp.toPx()
        )
    }
}

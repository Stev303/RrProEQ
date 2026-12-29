package com.rr.proeq.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.proeq.ui.theme.LocalRrPalette
import com.rr.proeq.ui.theme.TabularNumStyle
import com.rr.proeq.ui.theme.rrTextFieldColors
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StudioKnob(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    valueFormatter: (Float) -> String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    unitLabel: String = "",
    accentColor: Color = LocalRrPalette.current.accentPrimary,
    knobSize: Dp = 70.dp,
    enabled: Boolean = true
) {
    val palette = LocalRrPalette.current
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var dragAccumulator by remember { mutableFloatStateOf(0f) }
    var showNumericDialog by remember { mutableStateOf(false) }

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val normalized = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val activeAccent = if (enabled) accentColor else palette.textMuted.copy(alpha = 0.55f)
    val capTop = if (palette.isLight) Color(0xFFFFFFFF) else Color(0xFFE1E5E9)
    val capBottom = if (palette.isLight) Color(0xFFDCE5EF) else Color(0xFF5A626B)

    Column(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label.uppercase(),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) palette.textSecondary else palette.textMuted,
            letterSpacing = 0.5.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(knobSize)
                .pointerInput(enabled, valueRange) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                        onTap = { showNumericDialog = true },
                        onDoubleTap = {
                            currentOnValueChange(defaultValue.coerceIn(valueRange.start, valueRange.endInclusive))
                        }
                    )
                }
                .pointerInput(enabled, valueRange) {
                    if (!enabled) return@pointerInput
                    detectDragGestures(
                        onDragStart = { dragAccumulator = currentValue },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val delta = (-dragAmount.y + dragAmount.x * 0.5f) / 180f * span
                            dragAccumulator = (dragAccumulator + delta)
                                .coerceIn(valueRange.start, valueRange.endInclusive)
                            currentOnValueChange(dragAccumulator)
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.size(knobSize)) {
                val strokeWidth = 5.5.dp.toPx()
                val arcPadding = strokeWidth / 2f + 2.dp.toPx()
                val arcDiameter = size.minDimension - arcPadding * 2f

                // Track arc
                drawArc(
                    color = palette.border,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(arcPadding, arcPadding),
                    size = Size(arcDiameter, arcDiameter),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Active glow halo
                if (enabled && normalized > 0.01f) {
                    drawArc(
                        color = activeAccent.copy(alpha = 0.20f),
                        startAngle = 135f,
                        sweepAngle = 270f * normalized,
                        useCenter = false,
                        topLeft = Offset(arcPadding, arcPadding),
                        size = Size(arcDiameter, arcDiameter),
                        style = Stroke(width = strokeWidth + 4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Active value arc
                drawArc(
                    color = activeAccent,
                    startAngle = 135f,
                    sweepAngle = 270f * normalized,
                    useCenter = false,
                    topLeft = Offset(arcPadding, arcPadding),
                    size = Size(arcDiameter, arcDiameter),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                val capRadius = (arcDiameter / 2f) - 6.dp.toPx()
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF303740), Color(0xFFD5DAE0), Color(0xFF68717B), Color(0xFF252B32)),
                        start = Offset(center.x - capRadius, center.y - capRadius),
                        end = Offset(center.x + capRadius, center.y + capRadius)
                    ),
                    radius = capRadius + 5.dp.toPx(),
                    center = center
                )
                drawCircle(
                    brush = Brush.verticalGradient(colors = listOf(capTop, capBottom)),
                    radius = capRadius,
                    center = center
                )
                drawCircle(
                    color = palette.border,
                    radius = capRadius,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )

                // Dial pointer
                val angleDeg = 135f + (270f * normalized)
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val innerR = capRadius * 0.28f
                val outerR = capRadius * 0.84f
                drawLine(
                    color = activeAccent,
                    start = Offset(
                        x = center.x + (cos(angleRad) * innerR).toFloat(),
                        y = center.y + (sin(angleRad) * innerR).toFloat()
                    ),
                    end = Offset(
                        x = center.x + (cos(angleRad) * outerR).toFloat(),
                        y = center.y + (sin(angleRad) * outerR).toFloat()
                    ),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Editable value pill (easy tap target)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .height(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (enabled) palette.recessed else palette.card.copy(alpha = 0.5f))
                .border(
                    width = 1.dp,
                    color = if (enabled) activeAccent.copy(alpha = 0.45f) else palette.borderSubtle,
                    shape = RoundedCornerShape(8.dp)
                )
                .clickable(enabled = enabled) { showNumericDialog = true }
                .padding(horizontal = 8.dp)
        ) {
            Text(
                text = valueFormatter(value),
                style = TabularNumStyle,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) palette.textPrimary else palette.textMuted,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            if (enabled) {
                Spacer(modifier = Modifier.width(3.dp))
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Ketik angka $label",
                    tint = activeAccent.copy(alpha = 0.85f),
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }

    if (showNumericDialog) {
        PrecisionNumericDialog(
            title = label.uppercase(),
            currentValue = value,
            valueRange = valueRange,
            defaultValue = defaultValue,
            unitLabel = unitLabel,
            accentColor = activeAccent,
            onDismiss = { showNumericDialog = false },
            onConfirmValue = { newVal ->
                currentOnValueChange(newVal.coerceIn(valueRange.start, valueRange.endInclusive))
                showNumericDialog = false
            }
        )
    }
}

@Composable
fun PrecisionNumericDialog(
    title: String,
    currentValue: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    unitLabel: String,
    accentColor: Color = LocalRrPalette.current.accentPrimary,
    onDismiss: () -> Unit,
    onConfirmValue: (Float) -> Unit
) {
    val palette = LocalRrPalette.current
    val initialText = remember(currentValue) {
        if (currentValue % 1f == 0f) {
            currentValue.toInt().toString()
        } else {
            String.format(Locale.US, "%.2f", currentValue).trimEnd('0').trimEnd('.')
        }
    }

    var textFieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = initialText,
                selection = TextRange(0, initialText.length)
            )
        )
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    fun submitInput() {
        val normalizedInput = textFieldValue.text.trim().replace(',', '.')
        val parsed = normalizedInput.toFloatOrNull()
        if (parsed == null || parsed.isNaN() || parsed.isInfinite()) {
            errorMessage = "Masukkan angka valid (contoh: $initialText)"
            return
        }
        onConfirmValue(parsed.coerceIn(valueRange.start, valueRange.endInclusive))
    }

    val minStr = if (valueRange.start % 1f == 0f) valueRange.start.toInt().toString()
    else String.format(Locale.US, "%.2f", valueRange.start).trimEnd('0').trimEnd('.')
    val maxStr = if (valueRange.endInclusive % 1f == 0f) valueRange.endInclusive.toInt().toString()
    else String.format(Locale.US, "%.2f", valueRange.endInclusive).trimEnd('0').trimEnd('.')
    val unitSuffix = if (unitLabel.isNotBlank()) " $unitLabel" else ""

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panel,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text(
                text = "Input Presisi: $title",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Rentang valid: $minStr s/d $maxStr$unitSuffix",
                    style = TabularNumStyle,
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )

                OutlinedTextField(
                    value = textFieldValue,
                    onValueChange = {
                        textFieldValue = it
                        errorMessage = null
                    },
                    singleLine = true,
                    label = { Text("Nilai$unitSuffix") },
                    suffix = if (unitLabel.isNotBlank()) {
                        { Text(unitLabel, color = accentColor, fontWeight = FontWeight.Bold) }
                    } else null,
                    colors = rrTextFieldColors(palette),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitInput() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )

                errorMessage?.let { err ->
                    Text(
                        text = err,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.danger
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onConfirmValue(defaultValue.coerceIn(valueRange.start, valueRange.endInclusive))
                    },
                    modifier = Modifier.height(42.dp)
                ) {
                    Text("Default", fontSize = 12.sp, color = palette.textSecondary)
                }

                Button(
                    onClick = { submitInput() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.height(42.dp)
                ) {
                    Text("Terapkan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(42.dp)) {
                Text("Batal", color = palette.textSecondary)
            }
        }
    )
}

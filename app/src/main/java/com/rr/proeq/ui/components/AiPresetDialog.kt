package com.rr.proeq.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.proeq.model.RrProEqPreset
import com.rr.proeq.preset.GeminiPresetParser
import com.rr.proeq.ui.theme.LocalRrPalette
import com.rr.proeq.ui.components.prismaticMenuMotion
import com.rr.proeq.ui.theme.TabularNumStyle
import com.rr.proeq.ui.theme.rrTextFieldColors
import com.rr.proeq.ui.components.studioRackChrome
import java.util.Locale
import kotlin.math.abs

@Composable
fun AiPresetDialog(
    onDismiss: () -> Unit,
    onCopyPromptToClipboard: (String) -> Unit,
    onReadClipboardText: () -> String,
    onApplyAndSavePreset: (preset: RrProEqPreset, saveToDb: Boolean) -> Unit
) {
    val palette = LocalRrPalette.current
    var desiredSound by remember { mutableStateOf("") }
    var jsonInput by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val quickIdeas = remember {
        listOf(
            "Pop Rock vokal tebal",
            "Dangdut kendang bulat",
            "Atmosfer konser lembut",
            "Karaoke vokal tipis"
        )
    }

    val parsedPreview = remember(jsonInput) {
        if (jsonInput.isBlank()) null
        else GeminiPresetParser.parseFromGeminiResponse(jsonInput)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panel,
        shape = RoundedCornerShape(18.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Gemini AI Preset Bridge",
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary,
                    fontSize = 17.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).prismaticMenuMotion(intensity = 0.34f).studioRackChrome(palette.accentPrimary, cornerRadius = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Step 1: Build Prompt
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.recessed)
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "1. MINTA PRESET KE GEMINI AI",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.accentPrimary,
                        letterSpacing = 0.4.sp
                    )
                    OutlinedTextField(
                        value = desiredSound,
                        onValueChange = { desiredSound = it },
                        placeholder = { Text("Misal: Pop Rock Indonesia vokal jernih", fontSize = 11.5.sp) },
                        singleLine = true,
                        colors = rrTextFieldColors(palette),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickIdeas.forEach { idea ->
                            val selected = desiredSound == idea
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (selected) palette.accentPrimary.copy(alpha = 0.20f)
                                        else palette.card
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) palette.accentPrimary else palette.borderSubtle,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { desiredSound = idea }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = idea,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) palette.accentPrimary else palette.textSecondary
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val prompt = GeminiPresetParser.buildGeminiPromptTemplate(desiredSound)
                            onCopyPromptToClipboard(prompt)
                            statusMessage = "Prompt disalin! Tempel di Gemini AI, lalu salin jawaban JSON-nya."
                            isError = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salin Prompt Gemini AI", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Step 2: Paste JSON + Live Preview
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.recessed)
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "2. TEMPEL JSON GEMINI",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.accentTertiary,
                            letterSpacing = 0.4.sp
                        )
                        TextButton(
                            onClick = {
                                val clip = onReadClipboardText()
                                if (clip.isNotBlank()) {
                                    jsonInput = clip
                                    statusMessage = null
                                    isError = false
                                } else {
                                    statusMessage = "Clipboard kosong."
                                    isError = true
                                }
                            },
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, tint = palette.accentPrimary, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Paste", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = palette.accentPrimary)
                        }
                    }

                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = {
                            jsonInput = it
                            statusMessage = null
                        },
                        placeholder = { Text("Tempel JSON preset dari Gemini di sini...", fontSize = 11.5.sp) },
                        maxLines = 4,
                        colors = rrTextFieldColors(palette),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                    )

                    // Live parsed preview card (AI transparency!)
                    parsedPreview?.onSuccess { preview ->
                        val activeBands = preview.bands.count { abs(it.gainDb) > 0.15f }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.accentTertiary.copy(alpha = 0.12f))
                                .border(1.dp, palette.accentTertiary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.accentTertiary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Siap Diterapkan: ${preview.name}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.textPrimary
                                )
                            }
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%d/31 band aktif • Comp %.1f dB (%.1f:1) • 360° %s",
                                    activeBands,
                                    preview.compressor.thresholdDb,
                                    preview.compressor.ratio,
                                    if (preview.rotation360.enabled) "ON" else "OFF"
                                ),
                                style = TabularNumStyle,
                                fontSize = 10.5.sp,
                                color = palette.textSecondary
                            )
                        }
                    }?.onFailure { err ->
                        Text(
                            text = err.message ?: "Format JSON belum valid.",
                            fontSize = 11.sp,
                            color = palette.danger
                        )
                    }
                }

                statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        fontSize = 11.sp,
                        color = if (isError) palette.danger else palette.accentTertiary
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        parsedPreview
                            ?.onSuccess { parsed ->
                                onApplyAndSavePreset(parsed, false)
                                onDismiss()
                            }
                            ?.onFailure { err ->
                                statusMessage = err.message
                                isError = true
                            }
                    },
                    enabled = parsedPreview?.isSuccess == true,
                    modifier = Modifier.height(42.dp)
                ) {
                    Text("Pakai Saja", fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        parsedPreview
                            ?.onSuccess { parsed ->
                                onApplyAndSavePreset(parsed, true)
                                onDismiss()
                            }
                            ?.onFailure { err ->
                                statusMessage = err.message
                                isError = true
                            }
                    },
                    enabled = parsedPreview?.isSuccess == true,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentPrimary,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.height(42.dp)
                ) {
                    Text("Load & Simpan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(42.dp)) {
                Text("Tutup", color = palette.textSecondary)
            }
        }
    )
}

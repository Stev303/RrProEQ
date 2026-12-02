package com.rr.proeq.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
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
import com.rr.proeq.ui.theme.StudioCardDark
import com.rr.proeq.ui.theme.StudioCyan
import com.rr.proeq.ui.theme.StudioEmerald
import com.rr.proeq.ui.theme.StudioPanelDark
import com.rr.proeq.ui.theme.StudioRed
import com.rr.proeq.ui.theme.TextPrimary
import com.rr.proeq.ui.theme.TextSecondary

@Composable
fun AiPresetDialog(
    onDismiss: () -> Unit,
    onCopyPromptToClipboard: (String) -> Unit,
    onReadClipboardText: () -> String,
    onApplyAndSavePreset: (preset: RrProEqPreset, saveToDb: Boolean) -> Unit
) {
    var desiredSound by remember { mutableStateOf("") }
    var jsonInput by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioPanelDark,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = StudioCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Gemini AI Preset Bridge",
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    fontSize = 17.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioCardDark)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "1. Minta Preset ke Gemini AI",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = StudioCyan
                    )
                    OutlinedTextField(
                        value = desiredSound,
                        onValueChange = { desiredSound = it },
                        placeholder = { Text("Karakter suara (misal: Pop Rock Indonesia vokal tebal)", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            val prompt = GeminiPresetParser.buildGeminiPromptTemplate(desiredSound)
                            onCopyPromptToClipboard(prompt)
                            statusMessage = "Prompt disalin! Tempel di Gemini AI, lalu salin jawaban JSON-nya."
                            isError = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salin Prompt untuk Gemini AI", fontSize = 12.sp)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioCardDark)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "2. Tempel Jawaban JSON Gemini",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = StudioEmerald
                        )
                        TextButton(
                            onClick = {
                                val clip = onReadClipboardText()
                                if (clip.isNotBlank()) {
                                    jsonInput = clip
                                    statusMessage = "Teks dari clipboard ditempel."
                                    isError = false
                                } else {
                                    statusMessage = "Clipboard kosong."
                                    isError = true
                                }
                            }
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Paste Clipboard", fontSize = 11.sp, color = StudioCyan)
                        }
                    }

                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        placeholder = { Text("Tempel JSON preset dari Gemini di sini...", fontSize = 11.sp) },
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(105.dp)
                    )
                }

                statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        fontSize = 11.sp,
                        color = if (isError) StudioRed else StudioEmerald
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        GeminiPresetParser.parseFromGeminiResponse(jsonInput)
                            .onSuccess { parsed ->
                                onApplyAndSavePreset(parsed, false)
                                onDismiss()
                            }
                            .onFailure { err ->
                                statusMessage = err.message
                                isError = true
                            }
                    },
                    enabled = jsonInput.isNotBlank()
                ) {
                    Text("Pakai Saja", fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        GeminiPresetParser.parseFromGeminiResponse(jsonInput)
                            .onSuccess { parsed ->
                                onApplyAndSavePreset(parsed, true)
                                onDismiss()
                            }
                            .onFailure { err ->
                                statusMessage = err.message
                                isError = true
                            }
                    },
                    enabled = jsonInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioCyan)
                ) {
                    Text("Load & Simpan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = TextSecondary)
            }
        }
    )
}

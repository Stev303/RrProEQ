package com.rr.proeq.ui.components

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.rr.proeq.assistant.AssistantAudioAnalysis
import com.rr.proeq.assistant.MusicAssistantProposal
import com.rr.proeq.model.RrProEqPreset
import com.rr.proeq.ui.theme.LocalRrPalette
import com.rr.proeq.ui.components.prismaticMenuMotion
import com.rr.proeq.ui.theme.rrTextFieldColors
import com.rr.proeq.ui.components.studioRackChrome
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun AiMusicAssistantDialog(
    currentPreset: RrProEqPreset,
    liveSpectrum: List<Float>,
    peakDbfs: Float,
    rmsDbfs: Float,
    spectralCentroidHz: Float,
    onDismiss: () -> Unit,
    onPreview: (RrProEqPreset) -> Unit,
    onApply: (RrProEqPreset) -> Unit,
    onUndoAll: () -> Unit,
    onSaveAsPreset: (RrProEqPreset) -> Unit,
    onOpenGeminiBridge: () -> Unit,
    onPropose: suspend (String, RrProEqPreset, AssistantAudioAnalysis) -> MusicAssistantProposal
) {
    val palette = LocalRrPalette.current
    val context = LocalContext.current
    var command by remember { mutableStateOf("") }
    var proposal by remember { mutableStateOf<MusicAssistantProposal?>(null) }
    var previewStarted by remember { mutableStateOf(false) }
    var isAnalyzing by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val messages = remember { mutableStateListOf<Pair<String, String>>() }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spoken.isNullOrBlank()) command = spoken
    }

    fun submitCommand() {
        val request = command.trim()
        if (request.isBlank() || isAnalyzing) return
        isAnalyzing = true
        coroutineScope.launch {
            val result = runCatching {
                onPropose(
                    request,
                    currentPreset,
                    AssistantAudioAnalysis(liveSpectrum, peakDbfs, rmsDbfs, spectralCentroidHz)
                )
            }.getOrElse { error ->
                MusicAssistantProposal(
                    reply = "Analisis gagal: ${error.message ?: "periksa koneksi dan endpoint backend."}",
                    preset = currentPreset,
                    spectrumSummary = "Tidak ada perubahan DSP yang disiapkan."
                )
            }
            proposal = result
            previewStarted = false
            messages.add(request to result.reply)
            command = ""
            isAnalyzing = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panel,
        shape = RoundedCornerShape(18.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = palette.accentPrimary, modifier = Modifier.size(21.dp))
                Spacer(Modifier.width(8.dp))
                Text("AI MUSIC ASSISTANT", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()).prismaticMenuMotion(intensity = 0.36f).studioRackChrome(palette.accentPrimary, cornerRadius = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text(
                    "Beri perintah lewat teks atau suara. Assistant membaca spektrum, peak, RMS, dan centroid audio aktif untuk menghitung koreksi DSP.",
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                val liveLow = liveSpectrum.take(8).average().toFloat().coerceIn(0f, 1f)
                val liveMid = liveSpectrum.drop(8).take(13).average().toFloat().coerceIn(0f, 1f)
                val liveHigh = liveSpectrum.drop(21).take(10).average().toFloat().coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.fillMaxWidth().background(palette.recessed, RoundedCornerShape(9.dp)).padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("Analisis spektrum real-time", color = palette.accentPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (liveSpectrum.any { it > 0.01f })
                            String.format(Locale.US, "LOW %.0f%%  •  MID %.0f%%  •  HIGH %.0f%%  •  Peak %.1f dBFS  •  RMS %.1f dBFS  •  Centroid %.0f Hz", liveLow * 100f, liveMid * 100f, liveHigh * 100f, peakDbfs, rmsDbfs, spectralCentroidHz)
                        else "Belum ada sinyal terukur dari sesi audio yang didukung.",
                        color = palette.textSecondary,
                        fontSize = 10.sp
                    )
                }
                if (messages.isEmpty()) {
                    Text(
                        "Contoh: “bass lebih tegas”, “vokal lebih jelas”, “buat lebih hangat”, atau “seimbangkan audio”.",
                        color = palette.accentSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                messages.takeLast(4).forEach { (user, answer) ->
                    Column(
                        modifier = Modifier.fillMaxWidth().background(palette.recessed, RoundedCornerShape(9.dp)).padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Anda: $user", color = palette.textPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                        Text("Assistant: $answer", color = palette.textSecondary, fontSize = 10.5.sp, lineHeight = 14.sp)
                    }
                }
                proposal?.let { item ->
                    Column(
                        modifier = Modifier.fillMaxWidth().border(1.dp, palette.accentPrimary.copy(alpha = 0.45f), RoundedCornerShape(10.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text("Analisis real-time", color = palette.accentPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(item.spectrumSummary, color = palette.textSecondary, fontSize = 10.5.sp)
                        Text(
                            "Preview mengubah suara sementara. Terapkan untuk mempertahankan perubahan, atau Undo untuk mengembalikan semua DSP.",
                            color = palette.textMuted,
                            fontSize = 10.sp,
                            lineHeight = 14.sp
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = command,
                        onValueChange = { command = it },
                        placeholder = { Text(if (isAnalyzing) "Menganalisis audio…" else "Ketik perintah audio…", fontSize = 11.sp) },
                        singleLine = true,
                        colors = rrTextFieldColors(palette),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Ucapkan perintah audio")
                        }
                        runCatching { voiceLauncher.launch(intent) }
                    }) {
                        Icon(Icons.Default.Mic, contentDescription = "Perintah suara", tint = palette.accentSecondary)
                    }
                    IconButton(onClick = { submitCommand() }, enabled = !isAnalyzing) {
                        Icon(Icons.Default.Send, contentDescription = "Kirim perintah", tint = palette.accentPrimary)
                    }
                }
                proposal?.let { item ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onPreview(item.preset); previewStarted = true },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accentPrimary)
                        ) {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (previewStarted) "Preview ulang" else "Preview", fontSize = 10.sp)
                        }
                        Button(
                            onClick = { onApply(item.preset); previewStarted = false },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary, contentColor = palette.chassis)
                        ) { Text("Terapkan", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onUndoAll(); previewStarted = false },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accentSecondary)
                        ) {
                            Icon(Icons.Default.Restore, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Undo semua", fontSize = 10.sp)
                        }
                        OutlinedButton(
                            onClick = { onSaveAsPreset(item.preset) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accentTertiary)
                        ) {
                            Icon(Icons.Default.Save, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Simpan preset", fontSize = 10.sp)
                        }
                    }
                }
                TextButton(onClick = onOpenGeminiBridge, modifier = Modifier.align(Alignment.End)) {
                    Text("Buka Gemini AI Preset Bridge", color = palette.accentSecondary, fontSize = 10.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = palette.textSecondary) } }
    )
}

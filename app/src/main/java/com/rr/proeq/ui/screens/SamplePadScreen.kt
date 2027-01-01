package com.rr.proeq.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.proeq.audio.SamplePadAudioEngine
import com.rr.proeq.audio.SamplePadVoice
import com.rr.proeq.R
import com.rr.proeq.ui.components.prismaticMenuMotion
import com.rr.proeq.ui.components.studioRackChrome
import com.rr.proeq.ui.theme.LocalRrPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

@Composable
fun SamplePadScreen(modifier: Modifier = Modifier) {
    val palette = LocalRrPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) {
        context.getSharedPreferences("rr_sample_pad_imports", Context.MODE_PRIVATE)
    }
    val importedAudio = remember(context) {
        mutableStateMapOf<Int, ImportedPadAudio>().apply {
            SamplePadVoice.values().forEach { voice ->
                val path = preferences.getString("file_${voice.ordinal}", null)
                val name = preferences.getString("name_${voice.ordinal}", null)
                if (path != null && name != null && File(path).isFile) {
                    put(voice.ordinal, ImportedPadAudio(File(path), name))
                }
            }
        }
    }
    val padVolumes = remember(context) {
        mutableStateMapOf<Int, Float>().apply {
            SamplePadVoice.values().forEach { voice ->
                put(voice.ordinal, preferences.getFloat("volume_${voice.ordinal}", 1f).coerceIn(0f, 1f))
            }
        }
    }
    val columns = when {
        LocalConfiguration.current.screenWidthDp >= 840 -> 4
        LocalConfiguration.current.screenWidthDp >= 600 -> 3
        else -> 2
    }
    val bundledSamples = mapOf(
        0 to (R.raw.krik_krik_krik to "krik-krik-krik.mp3"),
        1 to (R.raw.kids_saying_yay to "kids-saying-yay-sound-effect_3.mp3"),
        2 to (R.raw.aplausos to "aplausos_2_FF42gBd.mp3"),
        3 to (R.raw.petir to "petir.mp3"),
        4 to (R.raw.suara_kambing to "suara-kambing.mp3")
    )
    var importTargetIndex by rememberSaveable { mutableIntStateOf(-1) }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val targetIndex = importTargetIndex
        val targetVoice = SamplePadVoice.values().getOrNull(targetIndex)
        if (uri != null && targetVoice != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) { copyAudioIntoAppStorage(context, uri, targetIndex) }
                }.onSuccess { imported ->
                    importedAudio[targetIndex] = imported
                    preferences.edit()
                        .putString("file_$targetIndex", imported.file.absolutePath)
                        .putString("name_$targetIndex", imported.displayName)
                        .apply()
                    Toast.makeText(context, "Audio dimasukkan ke pad ${targetVoice.title}.", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "Audio tidak dapat dimasukkan ke Sample Pad.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val accents = listOf(
        palette.accentPrimary,
        palette.accentSecondary,
        palette.accentSpatial,
        palette.accentTertiary
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .prismaticMenuMotion(intensity = 0.24f),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(palette.panel, palette.card, palette.panel)))
                .studioRackChrome(palette.accentPrimary)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "SAMPLE PAD",
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp
                )
            }
            Text(
                text = "Atur volume tiap pad. Ketuk untuk memutar; tekan ikon folder untuk memasukkan audio dari HP.",
                color = palette.textSecondary,
                fontSize = 11.sp
            )
            Text(
                text = "5 AUDIO BAWAAN  •  7 PAD KOSONG",
                color = palette.accentTertiary,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            )
        }

        SamplePadVoice.values().toList().chunked(columns).forEachIndexed { rowIndex, rowVoices ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowVoices.forEachIndexed { columnIndex, voice ->
                    SamplePadButton(
                        voice = voice,
                        accent = accents[(rowIndex * 4 + columnIndex) % accents.size],
                        importedName = importedAudio[voice.ordinal]?.displayName
                            ?: bundledSamples[voice.ordinal]?.second,
                        volume = padVolumes[voice.ordinal] ?: 1f,
                        onPlay = {
                            val customUri = importedAudio[voice.ordinal]?.file?.let { Uri.fromFile(it) }
                            val bundledResource = bundledSamples[voice.ordinal]?.first
                            val audioUri = customUri ?: bundledResource?.let {
                                Uri.parse("android.resource://${context.packageName}/$it")
                            }
                            if (audioUri != null) {
                                SamplePadAudioEngine.trigger(
                                    context = context,
                                    voice = voice,
                                    importedAudio = audioUri,
                                    volume = padVolumes[voice.ordinal] ?: 1f
                                )
                            }
                        },
                        onImport = {
                            importTargetIndex = voice.ordinal
                            audioPicker.launch(arrayOf("audio/*"))
                        },
                        onVolumeChange = { newVolume -> padVolumes[voice.ordinal] = newVolume },
                        onVolumeChangeFinished = {
                            preferences.edit()
                                .putFloat("volume_${voice.ordinal}", padVolumes[voice.ordinal] ?: 1f)
                                .apply()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(columns - rowVoices.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SamplePadButton(
    voice: SamplePadVoice,
    accent: Color,
    importedName: String?,
    volume: Float,
    onPlay: () -> Unit,
    onImport: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onVolumeChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRrPalette.current
    Column(
        modifier = modifier
            .height(142.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.19f), palette.card)))
            .studioRackChrome(accent, cornerRadius = 12.dp)
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onPlay, onLongClick = onImport)
            .padding(horizontal = 7.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!importedName.isNullOrBlank()) {
                Text(
                    text = importedName,
                    color = palette.textPrimary,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            IconButton(onClick = onImport, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = "Masukkan audio ke pad ${voice.ordinal + 1}",
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "VOLUME",
                color = palette.textSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${(volume * 100).toInt()}%",
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Slider(
            value = volume,
            onValueChange = onVolumeChange,
            onValueChangeFinished = onVolumeChangeFinished,
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private data class ImportedPadAudio(val file: File, val displayName: String)

private fun copyAudioIntoAppStorage(context: Context, uri: Uri, padIndex: Int): ImportedPadAudio {
    val displayName = context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null
    )?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }?.takeIf { it.isNotBlank() } ?: "Audio ${padIndex + 1}"

    val directory = File(context.filesDir, "sample_pad_audio")
    if (!directory.exists() && !directory.mkdirs()) throw IOException("Cannot create sample pad folder")

    val temporaryFile = File(directory, "pad_$padIndex.tmp")
    val targetFile = File(directory, "pad_$padIndex.audio")
    context.contentResolver.openInputStream(uri)?.use { input ->
        temporaryFile.outputStream().buffered().use { output -> input.copyTo(output) }
    } ?: throw IOException("Cannot open selected audio")

    if (temporaryFile.length() == 0L) {
        temporaryFile.delete()
        throw IOException("Selected audio is empty")
    }
    if (targetFile.exists() && !targetFile.delete()) throw IOException("Cannot replace sample pad audio")
    if (!temporaryFile.renameTo(targetFile)) {
        temporaryFile.copyTo(targetFile, overwrite = true)
        temporaryFile.delete()
    }
    return ImportedPadAudio(targetFile, displayName)
}

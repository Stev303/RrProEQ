package com.rr.proeq

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rr.proeq.audio.AudioEngineService
import com.rr.proeq.ui.MainViewModel
import com.rr.proeq.ui.components.AiPresetDialog
import com.rr.proeq.ui.components.CompactStereoLevelMeter
import com.rr.proeq.ui.components.PresetManagerSheet
import com.rr.proeq.ui.components.SavePresetDialog
import com.rr.proeq.ui.screens.DynamicsScreen
import com.rr.proeq.ui.screens.EqScreen
import com.rr.proeq.ui.screens.Rotation360Screen
import com.rr.proeq.ui.theme.RrProEqTheme
import com.rr.proeq.ui.theme.StudioAmber
import com.rr.proeq.ui.theme.StudioBorderDark
import com.rr.proeq.ui.theme.StudioCardDark
import com.rr.proeq.ui.theme.StudioChassisDark
import com.rr.proeq.ui.theme.StudioCyan
import com.rr.proeq.ui.theme.StudioEmerald
import com.rr.proeq.ui.theme.StudioPanelDark
import com.rr.proeq.ui.theme.StudioPurple
import com.rr.proeq.ui.theme.TextPrimary
import com.rr.proeq.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val serviceIntent = Intent(this, AudioEngineService::class.java)
        ContextCompat.startForegroundService(this, serviceIntent)

        setContent {
            RrProEqTheme {
                RrProEqApp()
            }
        }
    }
}

@Composable
fun RrProEqApp(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val state by viewModel.engineUiState.collectAsState()
    val customPresets by viewModel.customPresets.collectAsState()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }
    var showPresetSheet by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.RECORD_AUDIO] == true) {
            AudioEngineService.getInstance()?.restartVisualizer()
        }
    }

    LaunchedEffect(Unit) {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    Scaffold(
        containerColor = StudioChassisDark,
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioPanelDark)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (state.isPoweredOn) StudioCyan.copy(alpha = 0.2f) else StudioCardDark)
                                .border(
                                    1.dp,
                                    if (state.isPoweredOn) StudioCyan else StudioBorderDark,
                                    CircleShape
                                )
                                .clickable { viewModel.togglePower(!state.isPoweredOn) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.PowerSettingsNew,
                                contentDescription = "Master Power",
                                tint = if (state.isPoweredOn) StudioCyan else TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Rr Pro EQ",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            if (state.isEngineAttached && state.isPoweredOn)
                                                StudioEmerald.copy(alpha = 0.2f)
                                            else StudioCardDark
                                        )
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = if (!state.isPoweredOn) "BYPASS"
                                        else if (state.rotation360.enabled) "31-BAND + 360°"
                                        else if (state.isEngineAttached) "31-BAND DSP"
                                        else "STANDBY",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (state.isEngineAttached && state.isPoweredOn) StudioEmerald else TextSecondary
                                    )
                                }
                            }
                            Text(
                                text = "Studio One Precision Audio Rack",
                                fontSize = 9.sp,
                                color = TextSecondary
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CompactStereoLevelMeter(level = state.outputLevel)
                        Spacer(modifier = Modifier.width(6.dp))

                        IconButton(
                            onClick = { showAiDialog = true },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioEmerald.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Gemini AI Preset",
                                tint = StudioEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        IconButton(
                            onClick = { showSaveDialog = true },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioCardDark)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = "Simpan Preset",
                                tint = if (state.isPresetModified) StudioAmber else StudioCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Preset Selector Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioCardDark)
                        .border(1.dp, StudioBorderDark, RoundedCornerShape(8.dp))
                        .clickable { showPresetSheet = true }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = StudioCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = state.activePresetName + if (state.isPresetModified) " *" else "",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "PRESETS",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = StudioCyan
                    )
                }

                // 3-Tab Studio Navigation Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0C0E11))
                        .border(1.dp, StudioBorderDark, RoundedCornerShape(8.dp))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StudioTabButton(
                        title = "PRO EQ",
                        selected = selectedTab == 0,
                        accent = StudioCyan,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.weight(1f)
                    )
                    StudioTabButton(
                        title = "COMP & KNOBS",
                        selected = selectedTab == 1,
                        accent = StudioAmber,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.weight(1f)
                    )
                    StudioTabButton(
                        title = "360° AUDIO",
                        selected = selectedTab == 2,
                        accent = StudioPurple,
                        showActiveDot = state.isPoweredOn && state.rotation360.enabled,
                        onClick = { selectedTab = 2 },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> EqScreen(
                    bands = state.bands,
                    spectrumMagnitudes = state.spectrumMagnitudes,
                    isPoweredOn = state.isPoweredOn,
                    onUpdateBand = { viewModel.updateBand(it) },
                    onResetFlat = { viewModel.resetFlat() }
                )
                1 -> DynamicsScreen(
                    compressor = state.compressor,
                    knobs = state.knobs,
                    gainReductionDb = state.estimatedGainReductionDb,
                    isPoweredOn = state.isPoweredOn,
                    onUpdateCompressor = { viewModel.updateCompressor(it) },
                    onUpdateKnobs = { viewModel.updateKnobs(it) }
                )
                else -> Rotation360Screen(
                    rotation360 = state.rotation360,
                    currentAngleDeg = state.currentRotationAngleDeg,
                    currentPanBalance = state.currentPanBalance,
                    isPoweredOn = state.isPoweredOn,
                    onUpdateRotation360 = { viewModel.updateRotation360(it) }
                )
            }
        }
    }

    if (showSaveDialog) {
        SavePresetDialog(
            currentPresetId = state.activePresetId,
            currentPresetName = state.activePresetName,
            currentCategory = state.activePresetCategory,
            onDismiss = { showSaveDialog = false },
            onSaveAsNew = { name -> viewModel.saveAsNewPreset(name) },
            onOverwriteExisting = { name -> viewModel.overwriteCurrentPreset(name) }
        )
    }

    if (showAiDialog) {
        AiPresetDialog(
            onDismiss = { showAiDialog = false },
            onCopyPromptToClipboard = { prompt ->
                viewModel.copyToClipboard("Gemini Rr Pro EQ Prompt", prompt)
            },
            onReadClipboardText = { viewModel.readFromClipboard() },
            onApplyAndSavePreset = { preset, saveToDb ->
                viewModel.applyAndOptionallySaveAiPreset(preset, saveToDb)
            }
        )
    }

    if (showPresetSheet) {
        PresetManagerSheet(
            factoryPresets = viewModel.factoryPresets,
            customPresets = customPresets,
            activePresetId = state.activePresetId,
            activePresetName = state.activePresetName,
            onDismiss = { showPresetSheet = false },
            onLoadPreset = { viewModel.loadPreset(it) },
            onDuplicatePreset = { viewModel.duplicatePreset(it) },
            onRenamePreset = { id, newName -> viewModel.renamePreset(id, newName) },
            onDeletePreset = { id -> viewModel.deletePreset(id) },
            onDeleteMultiplePresets = { ids -> viewModel.deleteMultiplePresets(ids) },
            onExportPresetJson = { preset -> viewModel.exportPresetJsonToClipboard(preset) }
        )
    }
}

@Composable
private fun StudioTabButton(
    title: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showActiveDot: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Text(
            text = title,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (selected) accent else TextSecondary,
            maxLines = 1
        )
        if (showActiveDot) {
            Spacer(modifier = Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(StudioEmerald)
            )
        }
    }
}

package com.rr.proeq.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.rr.proeq.model.PresetCategory
import com.rr.proeq.model.RrProEqPreset
import com.rr.proeq.ui.theme.StudioAmber
import com.rr.proeq.ui.theme.StudioBorderDark
import com.rr.proeq.ui.theme.StudioCardDark
import com.rr.proeq.ui.theme.StudioCyan
import com.rr.proeq.ui.theme.StudioEmerald
import com.rr.proeq.ui.theme.StudioPanelDark
import com.rr.proeq.ui.theme.StudioRed
import com.rr.proeq.ui.theme.TextPrimary
import com.rr.proeq.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetManagerSheet(
    factoryPresets: List<RrProEqPreset>,
    customPresets: List<RrProEqPreset>,
    activePresetId: Long,
    activePresetName: String,
    onDismiss: () -> Unit,
    onLoadPreset: (RrProEqPreset) -> Unit,
    onDuplicatePreset: (RrProEqPreset) -> Unit,
    onRenamePreset: (id: Long, newName: String) -> Unit,
    onDeletePreset: (id: Long) -> Unit,
    onDeleteMultiplePresets: (ids: List<Long>) -> Unit,
    onExportPresetJson: (RrProEqPreset) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") }
    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }

    var presetPendingDelete by remember { mutableStateOf<RrProEqPreset?>(null) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var presetPendingRename by remember { mutableStateOf<RrProEqPreset?>(null) }
    var renameText by remember { mutableStateOf("") }

    val allPresets = remember(factoryPresets, customPresets) {
        customPresets + factoryPresets
    }

    val filteredPresets = remember(allPresets, searchQuery, selectedFilter) {
        allPresets.filter { preset ->
            val matchesQuery = preset.name.contains(searchQuery, ignoreCase = true)
            val matchesTab = when (selectedFilter) {
                "USER" -> preset.category == PresetCategory.USER
                "GEMINI_AI" -> preset.category == PresetCategory.GEMINI_AI
                "FACTORY" -> preset.category == PresetCategory.FACTORY
                else -> true
            }
            matchesQuery && matchesTab
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioPanelDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Manajemen Preset (${allPresets.size})",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                if (customPresets.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (multiSelectMode && selectedIds.isNotEmpty()) {
                            Button(
                                onClick = { confirmBatchDelete = true },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioRed),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Hapus (${selectedIds.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        TextButton(
                            onClick = {
                                multiSelectMode = !multiSelectMode
                                selectedIds = emptySet()
                            }
                        ) {
                            Text(
                                text = if (multiSelectMode) "Selesai" else "Pilih Hapus",
                                color = if (multiSelectMode) StudioAmber else StudioCyan,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                placeholder = { Text("Cari nama preset...", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            val tabs = listOf(
                "ALL" to "Semua (${allPresets.size})",
                "USER" to "Preset Saya (${customPresets.count { it.category == PresetCategory.USER }})",
                "GEMINI_AI" to "Gemini AI (${customPresets.count { it.category == PresetCategory.GEMINI_AI }})",
                "FACTORY" to "Bawaan (${factoryPresets.size})"
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(tabs) { (key, title) ->
                    FilterChip(
                        selected = selectedFilter == key,
                        onClick = { selectedFilter = key },
                        label = { Text(title, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioCyan.copy(alpha = 0.25f),
                            selectedLabelColor = StudioCyan,
                            containerColor = StudioCardDark,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredPresets, key = { "${it.category.name}_${it.id}_${it.name}" }) { preset ->
                    val isFactory = preset.category == PresetCategory.FACTORY
                    val isActive = preset.id == activePresetId && preset.name == activePresetName
                    val isChecked = selectedIds.contains(preset.id)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isActive) StudioCardDark else androidx.compose.ui.graphics.Color(0xFF14171C))
                            .border(
                                width = 1.dp,
                                color = if (isActive) StudioCyan else StudioBorderDark,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                if (multiSelectMode && !isFactory) {
                                    selectedIds = if (isChecked) selectedIds - preset.id else selectedIds + preset.id
                                } else {
                                    onLoadPreset(preset)
                                    onDismiss()
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (multiSelectMode && !isFactory) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    selectedIds = if (checked) selectedIds + preset.id else selectedIds - preset.id
                                }
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isActive) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = StudioCyan,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                }
                                Text(
                                    text = preset.name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val badgeColor = when (preset.category) {
                                    PresetCategory.GEMINI_AI -> StudioEmerald
                                    PresetCategory.USER -> StudioAmber
                                    PresetCategory.FACTORY -> TextSecondary
                                }
                                Icon(
                                    imageVector = when (preset.category) {
                                        PresetCategory.GEMINI_AI -> Icons.Default.AutoAwesome
                                        PresetCategory.FACTORY -> Icons.Default.Lock
                                        else -> Icons.Default.Edit
                                    },
                                    contentDescription = null,
                                    tint = badgeColor,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = preset.category.displayName,
                                    fontSize = 10.sp,
                                    color = badgeColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onDuplicatePreset(preset) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.ContentCopy,
                                    contentDescription = "Gandakan",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            IconButton(
                                onClick = { onExportPresetJson(preset) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.Share,
                                    contentDescription = "Salin JSON",
                                    tint = StudioCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            if (!isFactory) {
                                IconButton(
                                    onClick = {
                                        presetPendingRename = preset
                                        renameText = preset.name
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Ganti Nama",
                                        tint = StudioAmber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { presetPendingDelete = preset },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Hapus Preset",
                                        tint = StudioRed,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    presetPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { presetPendingDelete = null },
            containerColor = StudioPanelDark,
            title = { Text("Hapus Preset?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Preset '${target.name}' akan dihapus permanen dari database.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePreset(target.id)
                        presetPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioRed)
                ) {
                    Text("Hapus", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { presetPendingDelete = null }) {
                    Text("Batal", color = TextSecondary)
                }
            }
        )
    }

    if (confirmBatchDelete) {
        AlertDialog(
            onDismissRequest = { confirmBatchDelete = false },
            containerColor = StudioPanelDark,
            title = { Text("Hapus ${selectedIds.size} Preset?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Semua preset terpilih akan dihapus permanen.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMultiplePresets(selectedIds.toList())
                        selectedIds = emptySet()
                        multiSelectMode = false
                        confirmBatchDelete = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioRed)
                ) {
                    Text("Hapus Semua", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmBatchDelete = false }) {
                    Text("Batal", color = TextSecondary)
                }
            }
        )
    }

    presetPendingRename?.let { target ->
        AlertDialog(
            onDismissRequest = { presetPendingRename = null },
            containerColor = StudioPanelDark,
            title = { Text("Ganti Nama Preset", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameText.isNotBlank()) {
                            onRenamePreset(target.id, renameText.trim())
                            presetPendingRename = null
                        }
                    },
                    enabled = renameText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioCyan)
                ) {
                    Text("Simpan", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { presetPendingRename = null }) {
                    Text("Batal", color = TextSecondary)
                }
            }
        )
    }
}

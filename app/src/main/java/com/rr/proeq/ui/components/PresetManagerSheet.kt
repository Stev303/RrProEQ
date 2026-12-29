package com.rr.proeq.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import com.rr.proeq.model.PresetCategory
import com.rr.proeq.model.RrProEqPreset
import com.rr.proeq.ui.theme.LocalRrPalette
import com.rr.proeq.ui.components.prismaticMenuMotion
import com.rr.proeq.ui.theme.rrTextFieldColors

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
    onExportPresetJson: (RrProEqPreset) -> Unit,
    onImportPresetJson: () -> Unit
) {
    val palette = LocalRrPalette.current
    val uriHandler = LocalUriHandler.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") }
    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var renameTarget by remember { mutableStateOf<RrProEqPreset?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<RrProEqPreset?>(null) }
    var confirmBatchDelete by remember { mutableStateOf(false) }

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
        containerColor = palette.panel
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(bottom = 24.dp)
                .prismaticMenuMotion(intensity = 0.34f)
                .studioRackChrome(palette.accentSpatial),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Manajemen Preset Studio",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (customPresets.isNotEmpty()) {
                        if (multiSelectMode && selectedIds.isNotEmpty()) {
                            Button(
                                onClick = { confirmBatchDelete = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.danger,
                                    contentColor = palette.onAccent
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text("Hapus (${selectedIds.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        TextButton(
                            onClick = {
                                multiSelectMode = !multiSelectMode
                                selectedIds = emptySet()
                            },
                            modifier = Modifier.height(38.dp)
                        ) {
                            Text(
                                text = if (multiSelectMode) "Batal" else "Pilih",
                                color = palette.accentPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = palette.textSecondary)
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari nama preset...", fontSize = 12.5.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Hapus pencarian", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                colors = rrTextFieldColors(palette),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = onImportPresetJson,
                modifier = Modifier.fillMaxWidth().height(38.dp),
                border = BorderStroke(1.dp, palette.accentPrimary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accentPrimary)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("Impor preset dari clipboard", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = { uriHandler.openUri("https://github.com/Stev303/RrProEQ/issues?q=is%3Aissue+%22%5BPreset%5D%22") },
                modifier = Modifier.fillMaxWidth().height(38.dp),
                border = BorderStroke(1.dp, palette.accentSecondary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accentSecondary)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("Marketplace preset komunitas", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }

            val tabs = listOf(
                "ALL" to "Semua (${allPresets.size})",
                "USER" to "Saya (${customPresets.count { it.category == PresetCategory.USER }})",
                "GEMINI_AI" to "AI (${customPresets.count { it.category == PresetCategory.GEMINI_AI }})",
                "FACTORY" to "Factory (${factoryPresets.size})"
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(tabs) { (key, title) ->
                    FilterChip(
                        selected = selectedFilter == key,
                        onClick = { selectedFilter = key },
                        label = { Text(title, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentPrimary.copy(alpha = 0.20f),
                            selectedLabelColor = palette.accentPrimary,
                            containerColor = palette.card,
                            labelColor = palette.textSecondary
                        )
                    )
                }
            }

            if (filteredPresets.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.recessed)
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                        .padding(vertical = 28.dp, horizontal = 16.dp)
                ) {
                    Text(
                        text = "Tidak ada preset yang cocok",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Coba kata kunci lain atau tampilkan semua kategori.",
                        fontSize = 11.5.sp,
                        color = palette.textSecondary
                    )
                    OutlinedButton(
                        onClick = {
                            searchQuery = ""
                            selectedFilter = "ALL"
                        },
                        modifier = Modifier.height(40.dp)
                    ) {
                        Text("Reset Filter", fontSize = 12.sp, color = palette.accentPrimary)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredPresets, key = { "${it.category.name}_${it.id}_${it.name}" }) { preset ->
                        val isFactory = preset.category == PresetCategory.FACTORY
                        val isActive = preset.id == activePresetId && preset.name == activePresetName
                        val isChecked = selectedIds.contains(preset.id)
                        var rowMenuOpen by remember { mutableStateOf(false) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.verticalGradient(
                                        if (isActive) listOf(palette.accentPrimary.copy(alpha = 0.2f), palette.card, palette.accentPrimary.copy(alpha = 0.1f))
                                        else listOf(palette.card, palette.panel, palette.card)
                                    )
                                )
                                .studioRackChrome(if (isActive) palette.accentPrimary else palette.accentSecondary, cornerRadius = 12.dp, subtle = true)
                                .border(
                                    width = 1.dp,
                                    color = if (isActive) palette.accentPrimary else palette.borderSubtle,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    if (multiSelectMode && !isFactory) {
                                        selectedIds = if (isChecked) selectedIds - preset.id else selectedIds + preset.id
                                    } else {
                                        onLoadPreset(preset)
                                        onDismiss()
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = preset.name,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isActive) palette.accentPrimary else palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isActive) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "Aktif",
                                                tint = palette.accentPrimary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))
                                    val categoryLabel = when (preset.category) {
                                        PresetCategory.GEMINI_AI -> "Gemini AI"
                                        PresetCategory.USER -> "Preset Saya"
                                        PresetCategory.FACTORY -> "Factory Reference"
                                    }
                                    val badgeColor = when (preset.category) {
                                        PresetCategory.GEMINI_AI -> palette.accentTertiary
                                        PresetCategory.USER -> palette.accentSecondary
                                        PresetCategory.FACTORY -> palette.textSecondary
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = when (preset.category) {
                                                PresetCategory.GEMINI_AI -> Icons.Default.AutoAwesome
                                                PresetCategory.FACTORY -> Icons.Default.Lock
                                                PresetCategory.USER -> Icons.Default.Edit
                                            },
                                            contentDescription = null,
                                            tint = badgeColor,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = "$categoryLabel${if (preset.rotation360.enabled) " • 360° ON" else ""}",
                                            fontSize = 10.5.sp,
                                            color = badgeColor
                                        )
                                    }
                                }
                            }

                            if (!multiSelectMode) {
                                Box {
                                    IconButton(
                                        onClick = { rowMenuOpen = true },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = "Opsi Preset",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = rowMenuOpen,
                                        onDismissRequest = { rowMenuOpen = false },
                                        modifier = Modifier
                                            .background(palette.panel)
                                            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                                    ) {
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = palette.accentPrimary)
                                            },
                                            text = { Text("Gandakan", color = palette.textPrimary, fontSize = 13.sp) },
                                            onClick = {
                                                rowMenuOpen = false
                                                onDuplicatePreset(preset)
                                            }
                                        )
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(Icons.Default.Share, contentDescription = null, tint = palette.accentTertiary)
                                            },
                                            text = { Text("Salin JSON", color = palette.textPrimary, fontSize = 13.sp) },
                                            onClick = {
                                                rowMenuOpen = false
                                                onExportPresetJson(preset)
                                            }
                                        )
                                        if (!isFactory) {
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(Icons.Default.Edit, contentDescription = null, tint = palette.accentSecondary)
                                                },
                                                text = { Text("Ganti Nama", color = palette.textPrimary, fontSize = 13.sp) },
                                                onClick = {
                                                    rowMenuOpen = false
                                                    renameTarget = preset
                                                    renameText = preset.name
                                                }
                                            )
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(Icons.Default.Delete, contentDescription = null, tint = palette.danger)
                                                },
                                                text = { Text("Hapus", color = palette.danger, fontSize = 13.sp) },
                                                onClick = {
                                                    rowMenuOpen = false
                                                    deleteTarget = preset
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = palette.panel,
            shape = RoundedCornerShape(18.dp),
            title = { Text("Hapus Preset?", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Preset \"${target.name}\" akan dihapus permanen dari perangkat ini.",
                    color = palette.textSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePreset(target.id)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.danger),
                    modifier = Modifier.height(42.dp)
                ) {
                    Text("Hapus", fontWeight = FontWeight.Bold, color = palette.onAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }, modifier = Modifier.height(42.dp)) {
                    Text("Batal", color = palette.textSecondary)
                }
            }
        )
    }

    if (confirmBatchDelete) {
        AlertDialog(
            onDismissRequest = { confirmBatchDelete = false },
            containerColor = palette.panel,
            shape = RoundedCornerShape(18.dp),
            title = { Text("Hapus ${selectedIds.size} Preset?", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Semua preset yang dicentang akan dihapus permanen dari database lokal.",
                    color = palette.textSecondary,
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
                    colors = ButtonDefaults.buttonColors(containerColor = palette.danger),
                    modifier = Modifier.height(42.dp)
                ) {
                    Text("Hapus Semua", fontWeight = FontWeight.Bold, color = palette.onAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmBatchDelete = false }, modifier = Modifier.height(42.dp)) {
                    Text("Batal", color = palette.textSecondary)
                }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = palette.panel,
            shape = RoundedCornerShape(18.dp),
            title = { Text("Ganti Nama Preset", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Nama Baru") },
                    colors = rrTextFieldColors(palette),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameText.isNotBlank()) {
                            onRenamePreset(target.id, renameText.trim())
                            renameTarget = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentPrimary,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.height(42.dp)
                ) {
                    Text("Simpan", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }, modifier = Modifier.height(42.dp)) {
                    Text("Batal", color = palette.textSecondary)
                }
            }
        )
    }
}

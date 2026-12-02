package com.rr.proeq.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.proeq.model.PresetCategory
import com.rr.proeq.ui.theme.StudioAmber
import com.rr.proeq.ui.theme.StudioCyan
import com.rr.proeq.ui.theme.StudioPanelDark
import com.rr.proeq.ui.theme.TextPrimary
import com.rr.proeq.ui.theme.TextSecondary

@Composable
fun SavePresetDialog(
    currentPresetId: Long,
    currentPresetName: String,
    currentCategory: PresetCategory,
    onDismiss: () -> Unit,
    onSaveAsNew: (name: String) -> Unit,
    onOverwriteExisting: (name: String) -> Unit
) {
    val canOverwrite = currentPresetId > 0L && currentCategory != PresetCategory.FACTORY
    var nameInput by remember {
        mutableStateOf(if (canOverwrite) currentPresetName else "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioPanelDark,
        title = {
            Text(
                text = "Simpan Preset Studio",
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Menyimpan seluruh 31-Band EQ, Compressor, Master Knobs, dan pengaturan 360° Audio ke database lokal.",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Nama Preset") },
                    placeholder = { Text("Contoh: 360° Konser / Bass Bulat") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (canOverwrite) {
                    OutlinedButton(
                        onClick = {
                            if (nameInput.isNotBlank()) {
                                onOverwriteExisting(nameInput.trim())
                                onDismiss()
                            }
                        },
                        enabled = nameInput.isNotBlank()
                    ) {
                        Text("Timpa (Update)", color = StudioAmber, fontSize = 12.sp)
                    }
                }
                Button(
                    onClick = {
                        if (nameInput.isNotBlank()) {
                            onSaveAsNew(nameInput.trim())
                            onDismiss()
                        }
                    },
                    enabled = nameInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioCyan)
                ) {
                    Text("Simpan Baru", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        }
    )
}

package com.rr.proeq.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.proeq.model.PresetCategory
import com.rr.proeq.ui.theme.LocalRrPalette
import com.rr.proeq.ui.components.prismaticMenuMotion
import com.rr.proeq.ui.theme.rrTextFieldColors
import com.rr.proeq.ui.components.studioRackChrome

@Composable
fun SavePresetDialog(
    currentPresetId: Long,
    currentPresetName: String,
    currentCategory: PresetCategory,
    onDismiss: () -> Unit,
    onSaveAsNew: (name: String) -> Unit,
    onOverwriteExisting: (name: String) -> Unit
) {
    val palette = LocalRrPalette.current
    val canOverwrite = currentPresetId > 0L && currentCategory != PresetCategory.FACTORY
    var nameInput by remember {
        mutableStateOf(if (canOverwrite) currentPresetName else "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panel,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text(
                text = "Simpan Preset Studio",
                fontWeight = FontWeight.ExtraBold,
                color = palette.textPrimary,
                fontSize = 17.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().prismaticMenuMotion(intensity = 0.3f).studioRackChrome(palette.accentSecondary, cornerRadius = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Menyimpan 31-Band EQ, Studio Compressor, Master Knobs, dan pengaturan 360° Audio ke perangkat Anda.",
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Nama Preset") },
                    placeholder = { Text("Contoh: Konser Lembut / Bass Bulat") },
                    singleLine = true,
                    colors = rrTextFieldColors(palette),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (nameInput.isNotBlank()) {
                                onSaveAsNew(nameInput.trim())
                                onDismiss()
                            }
                        }
                    ),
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
                        enabled = nameInput.isNotBlank(),
                        modifier = Modifier.height(42.dp)
                    ) {
                        Text("Timpa", color = palette.accentSecondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentPrimary,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.height(42.dp)
                ) {
                    Text("Simpan Baru", fontWeight = FontWeight.Bold, fontSize = 12.sp)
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

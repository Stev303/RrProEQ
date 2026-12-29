package com.rr.proeq.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rr.proeq.ui.theme.LocalRrPalette
import com.rr.proeq.ui.components.prismaticMenuMotion
import com.rr.proeq.ui.theme.SkinEngine
import com.rr.proeq.ui.theme.UiSkinMode
import com.rr.proeq.ui.components.studioRackChrome

@Composable
fun SkinSelectorDialog(
    onDismiss: () -> Unit,
    onSkinChanged: (UiSkinMode) -> Unit = {}
) {
    val context: Context = LocalContext.current
    val palette = LocalRrPalette.current
    val current = SkinEngine.currentMode

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.panel,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                .studioRackChrome(palette.accentPrimary, cornerRadius = 18.dp)
                .prismaticMenuMotion(intensity = 0.34f)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tema & UI Skin Studio",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary
                    )
                }

                Text(
                    text = "Ganti nuansa konsol secara instan tanpa memutus pemrosesan audio DSP.",
                    fontSize = 11.5.sp,
                    color = palette.textSecondary
                )

                UiSkinMode.values().forEach { mode ->
                    val selected = mode == current
                    val preview = SkinEngine.previewPalette(mode)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) preview.accentPrimary.copy(alpha = 0.14f) else palette.card)
                            .studioRackChrome(preview.accentPrimary, cornerRadius = 12.dp, subtle = true)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) preview.accentPrimary else palette.borderSubtle,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                SkinEngine.selectSkin(context, mode)
                                onSkinChanged(mode)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            // 3-dot palette swatch preview
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(preview.chassis)
                                    .border(1.dp, preview.border, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(preview.accentPrimary)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(preview.accentSecondary)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(preview.accentTertiary)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = mode.label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = mode.subtitle,
                                    fontSize = 10.5.sp,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Aktif",
                                tint = preview.accentPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.height(42.dp)) {
                        Text("Tutup", color = palette.textSecondary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

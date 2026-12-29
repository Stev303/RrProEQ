package com.rr.proeq.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rr.proeq.R
import com.rr.proeq.security.TrialLicenseManager
import com.rr.proeq.security.TrialLicenseUiState
import com.rr.proeq.ui.theme.LocalRrPalette
import com.rr.proeq.ui.components.prismaticMenuMotion
import com.rr.proeq.ui.components.studioRackChrome
import com.rr.proeq.ui.theme.TabularNumStyle
import com.rr.proeq.ui.theme.rrTextFieldColors
import java.net.URLEncoder

@Composable
fun ProActivationDialog(
    trialState: TrialLicenseUiState,
    isMandatoryLock: Boolean,
    onDismiss: () -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    onSubmitActivationKey: (String) -> Result<TrialLicenseUiState>,
    onReadClipboard: () -> String = { "" }
) {
    val palette = LocalRrPalette.current
    val context = LocalContext.current
    var activationInput by remember { mutableStateOf("") }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var showZoomedQris by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = {
            if (!isMandatoryLock) onDismiss()
        },
        properties = DialogProperties(
            dismissOnBackPress = !isMandatoryLock,
            dismissOnClickOutside = !isMandatoryLock,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = palette.chassis,
            modifier = Modifier.fillMaxSize().prismaticMenuMotion(intensity = 0.18f).studioRackChrome(palette.accentSecondary, subtle = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding()
            ) {
                // Pinned Top Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.panel)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (trialState.isProUnlocked) palette.accentTertiary.copy(alpha = 0.2f)
                                    else palette.accentSecondary.copy(alpha = 0.2f)
                                )
                        ) {
                            Icon(
                                imageVector = if (trialState.isProUnlocked) Icons.Default.Verified else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (trialState.isProUnlocked) palette.accentTertiary else palette.accentSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (trialState.isProUnlocked) "RR PRO EQ — PRO LIFETIME" else "AKTIVASI FULL ACCESS (QRIS)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = trialState.formatRemainingDetailed(),
                                style = TabularNumStyle,
                                fontSize = 11.sp,
                                color = when {
                                    trialState.isProUnlocked -> palette.accentTertiary
                                    trialState.isClockTampered || trialState.isTrialExpired -> palette.danger
                                    else -> palette.accentPrimary
                                }
                            )
                        }
                    }

                    if (!isMandatoryLock) {
                        IconButton(onClick = onDismiss, modifier = Modifier.size(42.dp)) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup",
                                tint = palette.textSecondary
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.border, thickness = 1.dp)

                if (trialState.isProUnlocked) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.panel)
                                .border(1.dp, palette.accentTertiary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = palette.accentTertiary,
                                modifier = Modifier.size(52.dp)
                            )
                            Text(
                                text = "Lisensi PRO Permanen Aktif!",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Seluruh fitur 31-Band Pro EQ, Studio Compressor, Master Knobs, Gemini AI Preset, dan Auto 360° 3D Audio terbuka selamanya pada perangkat ini.",
                                fontSize = 12.5.sp,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.recessed)
                                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                                    .padding(12.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("ID Perangkat Terdaftar:", fontSize = 10.5.sp, color = palette.textSecondary)
                                    Text(
                                        trialState.deviceId,
                                        style = TabularNumStyle,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accentPrimary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("Kode Lisensi Aktif:", fontSize = 10.5.sp, color = palette.textSecondary)
                                    Text(
                                        trialState.activatedLicenseKey,
                                        style = TabularNumStyle,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accentTertiary
                                    )
                                }
                            }
                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accentTertiary,
                                    contentColor = palette.onAccent
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Kembali ke Studio EQ", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Step 1: Static QRIS Card
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.panel)
                                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.QrCode2, contentDescription = null, tint = palette.accentPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "1. SCAN QRIS PEMBAYARAN",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = palette.accentPrimary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(palette.accentSecondary.copy(alpha = 0.2f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "${TrialLicenseManager.LICENSE_PRICE_LABEL} / Lifetime",
                                        style = TabularNumStyle,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = palette.accentSecondary
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.BottomEnd,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                                    .clickable { showZoomedQris = true }
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.qris_payment),
                                    contentDescription = "QRIS Pembayaran Rr Pro EQ",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .heightIn(max = 210.dp)
                                        .background(Color.White)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.Black.copy(alpha = 0.74f))
                                        .padding(horizontal = 7.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.ZoomIn, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Perbesar QRIS", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }

                            Text(
                                text = "Ketuk gambar QRIS untuk memperbesar • DANA, GoPay, OVO, ShopeePay & m-Banking.",
                                fontSize = 10.5.sp,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }

                        // Step 2: Unique Device ID + Send to WhatsApp
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.panel)
                                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "2. SALIN ID PERANGKAT & KIRIM BUKTI BAYAR",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.accentSecondary
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.recessed)
                                    .border(1.dp, palette.accentPrimary.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("ID PERANGKAT UNIK ANDA", fontSize = 9.5.sp, color = palette.textSecondary)
                                    Text(
                                        text = trialState.deviceId,
                                        style = TabularNumStyle,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = palette.accentPrimary,
                                        letterSpacing = 1.sp
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        onCopyText("ID Perangkat Rr Pro EQ", trialState.deviceId)
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(38.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Salin ID", fontSize = 11.5.sp)
                                }
                            }

                            Button(
                                onClick = {
                                    val msg = "Halo Admin Rr Pro EQ, saya sudah bayar via QRIS (${TrialLicenseManager.LICENSE_PRICE_LABEL}).\n" +
                                        "ID Perangkat saya: ${trialState.deviceId}\n" +
                                        "Mohon kirimkan Kode Aktivasi PRO Lifetime saya."
                                    val encoded = URLEncoder.encode(msg, "UTF-8")
                                    val url = "https://wa.me/${TrialLicenseManager.DEVELOPER_WHATSAPP_NUMBER}?text=$encoded"
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accentTertiary,
                                    contentColor = palette.onAccent
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Kirim ID & Bukti Bayar ke WhatsApp",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    // Sticky Bottom Activation Dock
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState())
                            .background(palette.panel)
                            .border(1.dp, palette.border)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "3. MASUKKAN KODE AKTIVASI PERANGKAT",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.accentTertiary
                        )

                        OutlinedTextField(
                            value = activationInput,
                            onValueChange = {
                                activationInput = it.uppercase()
                                feedbackMessage = null
                            },
                            placeholder = { Text("PRO-XXXX-XXXX-XXXX-XXXX", fontSize = 12.sp) },
                            singleLine = true,
                            colors = rrTextFieldColors(palette),
                            trailingIcon = {
                                TextButton(
                                    onClick = {
                                        val pasted = onReadClipboard()
                                        if (pasted.isNotBlank()) {
                                            activationInput = pasted.trim().uppercase()
                                            feedbackMessage = null
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = "Tempel", tint = palette.accentPrimary, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Tempel", fontSize = 11.sp, color = palette.accentPrimary, fontWeight = FontWeight.Bold)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        feedbackMessage?.let { msg ->
                            Text(
                                text = msg,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isError) palette.danger else palette.accentTertiary
                            )
                        }

                        Button(
                            onClick = {
                                onSubmitActivationKey(activationInput)
                                    .onSuccess {
                                        isError = false
                                        feedbackMessage = "Aktivasi berhasil! PRO Lifetime aktif."
                                    }
                                    .onFailure { err ->
                                        isError = true
                                        feedbackMessage = err.message
                                    }
                            },
                            enabled = activationInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accentPrimary,
                                contentColor = palette.onAccent,
                                disabledContainerColor = palette.card,
                                disabledContentColor = palette.textMuted
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(
                                text = "AKTIVASI FULL ACCESS SEKARANG",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showZoomedQris) {
        Dialog(
            onDismissRequest = { showZoomedQris = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.94f),
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { showZoomedQris = false }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.qris_payment),
                        contentDescription = "QRIS Fullscreen",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { showZoomedQris = false },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentPrimary,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Tutup Tampilan QRIS", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

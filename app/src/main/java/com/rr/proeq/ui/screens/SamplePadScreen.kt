package com.rr.proeq.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.proeq.audio.SamplePadAudioEngine
import com.rr.proeq.audio.SamplePadVoice
import com.rr.proeq.ui.components.prismaticMenuMotion
import com.rr.proeq.ui.components.studioRackChrome
import com.rr.proeq.ui.theme.LocalRrPalette

@Composable
fun SamplePadScreen(modifier: Modifier = Modifier) {
    val palette = LocalRrPalette.current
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
                text = "Ketuk pad untuk memainkan suara drum dan perkusi.",
                color = palette.textSecondary,
                fontSize = 11.sp
            )
            Text(
                text = "12 ONE-SHOT SOUNDS  •  44.1 kHz",
                color = palette.accentTertiary,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            )
        }

        SamplePadVoice.values().toList().chunked(4).forEachIndexed { rowIndex, rowVoices ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowVoices.forEachIndexed { columnIndex, voice ->
                    SamplePadButton(
                        voice = voice,
                        accent = accents[(rowIndex * 4 + columnIndex) % accents.size],
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(4 - rowVoices.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun SamplePadButton(
    voice: SamplePadVoice,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalRrPalette.current
    Column(
        modifier = modifier
            .height(88.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.19f), palette.card)))
            .studioRackChrome(accent, cornerRadius = 12.dp)
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .clickable { SamplePadAudioEngine.trigger(voice) }
            .padding(horizontal = 5.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = voice.title.uppercase(),
            color = palette.textPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
        Text(
            text = voice.detail,
            color = accent,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

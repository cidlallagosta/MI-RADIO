package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioChannelMode
import com.example.data.model.AudioMeterLevels
import com.example.localization.LocalAppStrings
import com.example.localization.LocalExtraStrings
import kotlin.math.ceil

/**
 * Dual-channel live stereo VU meter driven by real 16-bit PCM RMS and peak levels
 * emitted from RadioDspAudioProcessor.
 */
@Composable
fun VuMeterBar(
    levels: AudioMeterLevels,
    channelMode: AudioChannelMode,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val extra = LocalExtraStrings.current

    val smoothLeft by animateFloatAsState(
        targetValue = (levels.leftRms * 1.45f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 70),
        label = "vu_left",
    )
    val smoothRight by animateFloatAsState(
        targetValue = (levels.rightRms * 1.45f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 70),
        label = "vu_right",
    )
    val peakLeft by animateFloatAsState(
        targetValue = levels.peakLeft.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120),
        label = "vu_peak_left",
    )
    val peakRight by animateFloatAsState(
        targetValue = levels.peakRight.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120),
        label = "vu_peak_right",
    )

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val greenColor = Color(0xFF22C55E)
    val amberColor = Color(0xFFF59E0B)
    val redColor = Color(0xFFEF4444)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = extra.vuMeterTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (channelMode == AudioChannelMode.MONO) strings.monoLabel else strings.stereoLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp),
                        )
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                )
            }

            VuChannelRow(
                label = "L",
                level = smoothLeft,
                peak = peakLeft,
                trackColor = trackColor,
                greenColor = greenColor,
                amberColor = amberColor,
                redColor = redColor,
            )
            VuChannelRow(
                label = "R",
                level = smoothRight,
                peak = peakRight,
                trackColor = trackColor,
                greenColor = greenColor,
                amberColor = amberColor,
                redColor = redColor,
            )
        }
    }
}

@Composable
private fun VuChannelRow(
    label: String,
    level: Float,
    peak: Float,
    trackColor: Color,
    greenColor: Color,
    amberColor: Color,
    redColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(14.dp),
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(10.dp),
        ) {
            val segments = 24
            val gap = 3.dp.toPx()
            val segWidth = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(1f)
            val corner = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            val activeCount = ceil(level * segments).toInt().coerceIn(0, segments)
            val peakIndex = (peak * (segments - 1)).toInt().coerceIn(0, segments - 1)

            for (i in 0 until segments) {
                val x = i * (segWidth + gap)
                val segColor = when {
                    i >= 20 -> redColor
                    i >= 15 -> amberColor
                    else -> greenColor
                }
                val isLit = i < activeCount
                val isPeak = peak > 0.04f && i == peakIndex
                drawRoundRect(
                    color = when {
                        isLit -> segColor
                        isPeak -> segColor.copy(alpha = 0.85f)
                        else -> trackColor
                    },
                    topLeft = Offset(x, 0f),
                    size = Size(segWidth, size.height),
                    cornerRadius = corner,
                )
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt

private const val FM_MIN = 87.5f
private const val FM_MAX = 108.0f

@Composable
fun FmFrequencyDial(
    frequencyMhz: Float,
    stationMarkers: List<Float>,
    onFrequencyChange: (Float, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val cyanColor = MaterialTheme.colorScheme.secondary
    val tickColor = MaterialTheme.colorScheme.outline
    val surfaceDeep = MaterialTheme.colorScheme.surfaceContainerLowest
    val clamped = frequencyMhz.coerceIn(FM_MIN, FM_MAX)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Top numeric readout + stepper controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(
                    onClick = { onFrequencyChange((clamped - 0.1f).coerceAtLeast(FM_MIN), true) },
                    modifier = Modifier.testTag("dial_step_down"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Bajar frecuencia 0.1 MHz",
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.1f", clamped),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "MHz",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 10.dp),
                        )
                    }
                    Text(
                        text = "DIAL FM 87.5 – 108.0",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                FilledTonalIconButton(
                    onClick = { onFrequencyChange((clamped + 0.1f).coerceAtMost(FM_MAX), true) },
                    modifier = Modifier.testTag("dial_step_up"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Subir frecuencia 0.1 MHz",
                    )
                }
            }

            // Interactive Analog-Digital FM Scale
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .testTag("fm_frequency_dial_canvas")
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val freq = FM_MIN + ratio * (FM_MAX - FM_MIN)
                            onFrequencyChange(freq, true)
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val freq = FM_MIN + ratio * (FM_MAX - FM_MIN)
                            onFrequencyChange(freq, true)
                        }
                    },
            ) {
                val w = size.width
                val h = size.height
                val padX = 12.dp.toPx()
                val usableW = (w - padX * 2).coerceAtLeast(1f)

                // Recessed tuner glass track
                drawRoundRect(
                    color = surfaceDeep,
                    topLeft = Offset(0f, 4.dp.toPx()),
                    size = Size(w, h - 8.dp.toPx()),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                )

                // Active station markers (cyan dots along the band)
                stationMarkers.distinct().forEach { markerFreq ->
                    val ratio = ((markerFreq - FM_MIN) / (FM_MAX - FM_MIN)).coerceIn(0f, 1f)
                    val x = padX + ratio * usableW
                    drawCircle(
                        color = cyanColor.copy(alpha = 0.65f),
                        radius = 3.dp.toPx(),
                        center = Offset(x, 14.dp.toPx()),
                    )
                }

                // Ticks every 0.5 MHz from 87.5 to 108.0
                val steps = ((FM_MAX - FM_MIN) * 2).roundToInt()
                for (i in 0..steps) {
                    val freq = FM_MIN + i * 0.5f
                    val ratio = (freq - FM_MIN) / (FM_MAX - FM_MIN)
                    val x = padX + ratio * usableW
                    val isMajor = kotlin.math.abs(freq - freq.roundToInt()) < 0.01f && freq.roundToInt() % 2 == 0
                    val isMid = kotlin.math.abs(freq - freq.roundToInt()) < 0.01f
                    val tickHeight = when {
                        isMajor -> 22.dp.toPx()
                        isMid -> 14.dp.toPx()
                        else -> 8.dp.toPx()
                    }
                    val distToNeedle = kotlin.math.abs(freq - clamped)
                    val alpha = if (distToNeedle < 1.2f) 0.95f else 0.45f
                    val color = if (distToNeedle < 0.35f) primaryColor else tickColor.copy(alpha = alpha)

                    drawLine(
                        color = color,
                        start = Offset(x, h - 10.dp.toPx() - tickHeight),
                        end = Offset(x, h - 10.dp.toPx()),
                        strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.2.dp.toPx(),
                    )
                }

                // Glowing active tuning needle
                val needleRatio = ((clamped - FM_MIN) / (FM_MAX - FM_MIN)).coerceIn(0f, 1f)
                val needleX = padX + needleRatio * usableW

                // Subtle glow halo behind needle
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            primaryColor.copy(alpha = 0.25f),
                            Color.Transparent,
                        ),
                        startX = needleX - 24.dp.toPx(),
                        endX = needleX + 24.dp.toPx(),
                    ),
                    topLeft = Offset(needleX - 24.dp.toPx(), 4.dp.toPx()),
                    size = Size(48.dp.toPx(), h - 8.dp.toPx()),
                )

                // Crisp needle stem
                drawLine(
                    color = primaryColor,
                    start = Offset(needleX, 6.dp.toPx()),
                    end = Offset(needleX, h - 6.dp.toPx()),
                    strokeWidth = 3.dp.toPx(),
                )
                // Needle cap diamond/dot
                drawCircle(
                    color = primaryColor,
                    radius = 5.dp.toPx(),
                    center = Offset(needleX, 10.dp.toPx()),
                )
            }

            // Scale boundary labels
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf("88", "92", "96", "100", "104", "108").forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

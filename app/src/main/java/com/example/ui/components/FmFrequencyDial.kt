package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.localization.LocalExtraStrings
import java.util.Locale
import kotlin.math.roundToInt

private const val FM_MIN = 87.5f
private const val FM_MAX = 108.0f

@Composable
fun FmFrequencyDial(
    frequencyMhz: Float,
    stationMarkers: List<Float>,
    onFrequencyChange: (Float, Boolean) -> Unit,
    onExactFrequencySubmit: (Float) -> Unit = { onFrequencyChange(it, true) },
    modifier: Modifier = Modifier,
) {
    val extra = LocalExtraStrings.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val cyanColor = MaterialTheme.colorScheme.secondary
    val tickColor = MaterialTheme.colorScheme.outline
    val surfaceDeep = MaterialTheme.colorScheme.surfaceContainerLowest
    val clamped = frequencyMhz.coerceIn(FM_MIN, FM_MAX)
    var showFreqDialog by remember { mutableStateOf(false) }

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
            // Top numeric readout (clickable to type exact frequency) + large - / + buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(
                    onClick = { onExactFrequencySubmit((clamped - 0.1f).coerceAtLeast(FM_MIN)) },
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("dial_step_down"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = extra.freqStepDownDesc,
                        modifier = Modifier.size(26.dp),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(16.dp),
                        )
                        .clickable { showFreqDialog = true }
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("dial_frequency_readout"),
                ) {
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = extra.freqTapToEditHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                FilledTonalIconButton(
                    onClick = { onExactFrequencySubmit((clamped + 0.1f).coerceAtMost(FM_MAX)) },
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("dial_step_up"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = extra.freqStepUpDesc,
                        modifier = Modifier.size(26.dp),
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

                drawRoundRect(
                    color = surfaceDeep,
                    topLeft = Offset(0f, 4.dp.toPx()),
                    size = Size(w, h - 8.dp.toPx()),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                )

                stationMarkers.distinct().forEach { markerFreq ->
                    val ratio = ((markerFreq - FM_MIN) / (FM_MAX - FM_MIN)).coerceIn(0f, 1f)
                    val x = padX + ratio * usableW
                    drawCircle(
                        color = cyanColor.copy(alpha = 0.65f),
                        radius = 3.dp.toPx(),
                        center = Offset(x, 14.dp.toPx()),
                    )
                }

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

                val needleRatio = ((clamped - FM_MIN) / (FM_MAX - FM_MIN)).coerceIn(0f, 1f)
                val needleX = padX + needleRatio * usableW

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

                drawLine(
                    color = primaryColor,
                    start = Offset(needleX, 6.dp.toPx()),
                    end = Offset(needleX, h - 6.dp.toPx()),
                    strokeWidth = 3.dp.toPx(),
                )
                drawCircle(
                    color = primaryColor,
                    radius = 5.dp.toPx(),
                    center = Offset(needleX, 10.dp.toPx()),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf("87.5", "91.6", "95.7", "99.8", "103.9", "108.0").forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (showFreqDialog) {
        FrequencyInputDialog(
            initialFrequencyMhz = clamped,
            onDismiss = { showFreqDialog = false },
            onConfirm = { newFreq ->
                showFreqDialog = false
                onExactFrequencySubmit(newFreq)
            },
        )
    }
}

@Composable
fun FrequencyInputDialog(
    initialFrequencyMhz: Float,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit,
) {
    val extra = LocalExtraStrings.current
    var text by remember(initialFrequencyMhz) {
        mutableStateOf(String.format(Locale.US, "%.1f", initialFrequencyMhz.coerceIn(FM_MIN, FM_MAX)))
    }
    var showError by remember { mutableStateOf(false) }

    val trySubmit: () -> Unit = {
        val parsed = text.trim().replace(',', '.').toFloatOrNull()
        if (parsed != null && parsed in FM_MIN..FM_MAX) {
            onConfirm(parsed)
        } else {
            showError = true
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = extra.freqInputTitle,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(5)
                        text = filtered
                        showError = false
                    },
                    label = { Text(extra.freqInputHint) },
                    suffix = { Text("MHz") },
                    singleLine = true,
                    isError = showError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { trySubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dial_input_field"),
                )
                if (showError) {
                    Text(
                        text = extra.freqInputError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = trySubmit,
                modifier = Modifier.testTag("dial_input_confirm"),
            ) {
                Text(extra.freqInputConfirm)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(extra.closeLabel)
            }
        },
    )
}

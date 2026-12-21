package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowRight
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.StayCurrentLandscape
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RadioStation
import com.example.data.model.ScreenOrientationMode
import com.example.localization.LocalExtraStrings
import com.example.viewmodel.RadioUiState
import java.util.Locale
import kotlin.math.roundToInt

private const val CAR_FM_MIN = 87.5f
private const val CAR_FM_MAX = 108.0f
private const val SLOTS_PER_BANK = 6
private const val MAX_PRESET_SLOTS = 40
private const val TOTAL_BANKS = 7 // FM1..FM7 covers slots 1..40

// Automotive head-unit palette faithful to the dashboard stereo aesthetic
private val DeckBgTop = Color(0xFF0A1629)
private val DeckBgMid = Color(0xFF102A4B)
private val DeckBgBottom = Color(0xFF09121F)
private val DeckGlowBlue = Color(0xFF3FA9F5)
private val DeckActiveRed = Color(0xFFFF6E5C)
private val DeckPlateTop = Color(0xFF284364)
private val DeckPlateMid = Color(0xFF16273E)
private val DeckPlateBottom = Color(0xFF0E1B2D)
private val DeckBorderLight = Color(0xFF6B8FB8)
private val DeckTextWhite = Color(0xFFF5F8FC)
private val DeckTextMuted = Color(0xFFAAC0DA)

/**
 * Full automotive head-unit deck rendered when Car Mode is enabled.
 * Matches a classic 2x3 horizontal FM preset grid with top linear FM ruler,
 * huge centered RDS station name, clickable frequency input, -/+ step buttons,
 * BAND bank switcher covering all 40 favorites, and bottom quick toolbar.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CarRadioDeck(
    state: RadioUiState,
    onTogglePlayPause: () -> Unit,
    onPreviousStation: () -> Unit,
    onNextStation: () -> Unit,
    onDialChange: (Float, Boolean) -> Unit,
    onExactFrequencySubmit: (Float) -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onSaveCurrentToSlot: (Int) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenZoneSettings: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSettings: () -> Unit,
    onCycleOrientation: () -> Unit,
    onExitCarMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extra = LocalExtraStrings.current
    var activeBankIndex by remember { mutableIntStateOf(0) } // 0..6 => FM1..FM7
    var showFreqDialog by remember { mutableStateOf(false) }

    val favoritesBySlot = remember(state.favorites) {
        state.favorites.filter { it.presetSlot != null }.associateBy { it.presetSlot!! }
    }
    val current = state.currentStation
    val clampedFreq = state.dialFrequencyMhz.coerceIn(CAR_FM_MIN, CAR_FM_MAX)

    val bankStartSlot = activeBankIndex * SLOTS_PER_BANK + 1
    // Column-major order matching the car stereo photo:
    // Row 1: 1, 3, 5  |  Row 2: 2, 4, 6
    val row1Slots = listOf(bankStartSlot, bankStartSlot + 2, bankStartSlot + 4)
    val row2Slots = listOf(bankStartSlot + 1, bankStartSlot + 3, bankStartSlot + 5)

    val rdsShortTitle = remember(current?.name) {
        formatRdsShortTitle(current?.name ?: "Mi RADIO")
    }
    val subtitleText = remember(state.playback.liveIcyTitle, current?.name, state.activeZone.displayName, state.zoneTracking.detectedProvince?.name) {
        when {
            !state.playback.liveIcyTitle.isNullOrBlank() -> state.playback.liveIcyTitle
            current != null -> current.name
            else -> state.zoneTracking.detectedProvince?.name ?: state.activeZone.displayName
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DeckBgTop, DeckBgMid, DeckBgBottom),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val isCompactHeight = maxHeight < 480.dp
        val outerPadH = if (isCompactHeight) 14.dp else 16.dp
        val presetHeight = if (isCompactHeight) 52.dp else 66.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = outerPadH, vertical = if (isCompactHeight) 4.dp else 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Subtle top micro-bar: brand + zone + orientation + exit car mode
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Mi RADIO",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = DeckTextWhite,
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = DeckGlowBlue.copy(alpha = 0.2f),
                        modifier = Modifier.clickable(onClick = onOpenZoneSettings),
                    ) {
                        Text(
                            text = state.zoneTracking.detectedProvince?.name ?: state.activeZone.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = DeckTextWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = onCycleOrientation,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("car_deck_orientation_button"),
                    ) {
                        Icon(
                            imageVector = when (state.settings.screenOrientation) {
                                ScreenOrientationMode.AUTO -> Icons.Rounded.ScreenRotation
                                ScreenOrientationMode.PORTRAIT -> Icons.Rounded.StayCurrentPortrait
                                ScreenOrientationMode.LANDSCAPE -> Icons.Rounded.StayCurrentLandscape
                            },
                            contentDescription = extra.orientationButtonDesc,
                            tint = DeckTextWhite,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onExitCarMode,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("car_deck_exit_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloseFullscreen,
                            contentDescription = extra.carExitModeDesc,
                            tint = DeckTextMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // 1. Top linear FM scale ruler (87.50 .. 108.00) with glowing vertical indicator thumb
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isCompactHeight) 36.dp else 44.dp)
                        .testTag("car_deck_fm_ruler")
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val freq = CAR_FM_MIN + ratio * (CAR_FM_MAX - CAR_FM_MIN)
                                onDialChange(freq, true)
                            }
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val freq = CAR_FM_MIN + ratio * (CAR_FM_MAX - CAR_FM_MIN)
                                onDialChange(freq, true)
                            }
                        },
                ) {
                    val w = size.width
                    val h = size.height
                    val padX = 12.dp.toPx()
                    val usableW = (w - padX * 2).coerceAtLeast(1f)
                    val midY = h * 0.5f

                    // Subtle horizontal glass rail
                    drawLine(
                        color = Color(0xFF4F7AA8).copy(alpha = 0.65f),
                        start = Offset(padX, midY),
                        end = Offset(w - padX, midY),
                        strokeWidth = 2.dp.toPx(),
                    )

                    val totalTicks = 82 // every 0.25 MHz
                    for (i in 0..totalTicks) {
                        val ratio = i / totalTicks.toFloat()
                        val x = padX + ratio * usableW
                        val isMajor = i % 16 == 0 || i == totalTicks
                        val isMid = i % 4 == 0
                        val halfLen = when {
                            isMajor -> h * 0.40f
                            isMid -> h * 0.26f
                            else -> h * 0.16f
                        }
                        drawLine(
                            color = if (isMajor) DeckTextWhite.copy(alpha = 0.85f) else Color(0xFF7CA7D6).copy(alpha = 0.65f),
                            start = Offset(x, midY - halfLen),
                            end = Offset(x, midY + halfLen),
                            strokeWidth = if (isMajor) 2.dp.toPx() else 1.1.dp.toPx(),
                        )
                    }

                    // Glowing tuning thumb matching the photo
                    val needleRatio = ((clampedFreq - CAR_FM_MIN) / (CAR_FM_MAX - CAR_FM_MIN)).coerceIn(0f, 1f)
                    val needleX = padX + needleRatio * usableW

                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                DeckActiveRed.copy(alpha = 0.38f),
                                Color.Transparent,
                            ),
                            startX = needleX - 24.dp.toPx(),
                            endX = needleX + 24.dp.toPx(),
                        ),
                        topLeft = Offset(needleX - 24.dp.toPx(), 0f),
                        size = Size(48.dp.toPx(), h),
                    )
                    drawLine(
                        color = DeckActiveRed,
                        start = Offset(needleX, 0f),
                        end = Offset(needleX, h),
                        strokeWidth = 3.dp.toPx(),
                    )
                    drawRoundRect(
                        color = DeckTextWhite,
                        topLeft = Offset(needleX - 6.dp.toPx(), midY - 10.dp.toPx()),
                        size = Size(12.dp.toPx(), 20.dp.toPx()),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    listOf("87.50", "91.60", "95.70", "99.80", "103.90", "108.00").forEach { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (isCompactHeight) 11.sp else 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = DeckTextWhite.copy(alpha = 0.9f),
                        )
                    }
                }
            }

            // 2. Center RDS Station Display flanked by huge << and >> fine-tune seek buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = if (isCompactHeight) 2.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = { onExactFrequencySubmit((clampedFreq - 0.1f).coerceAtLeast(CAR_FM_MIN)) },
                    modifier = Modifier
                        .size(if (isCompactHeight) 56.dp else 64.dp)
                        .testTag("car_deck_seek_down"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardDoubleArrowLeft,
                        contentDescription = extra.freqStepDownDesc,
                        tint = DeckTextWhite,
                        modifier = Modifier.size(if (isCompactHeight) 40.dp else 46.dp),
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 2.dp else 6.dp),
                ) {
                    // Main RDS row: FM1 | HUGE STATION NAME | MHz
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "FM${activeBankIndex + 1}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = DeckTextWhite.copy(alpha = 0.92f),
                        )

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onTogglePlayPause)
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                                .testTag("car_deck_center_play_toggle"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (state.playback.isBuffering) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = DeckGlowBlue,
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (state.playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (state.playback.isPlaying) extra.pauseDesc else extra.playDesc,
                                        tint = if (state.playback.isPlaying) DeckGlowBlue else DeckTextMuted,
                                        modifier = Modifier.size(if (isCompactHeight) 22.dp else 26.dp),
                                    )
                                }
                                Text(
                                    text = rdsShortTitle,
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontSize = if (isCompactHeight) 32.sp else 40.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.sp,
                                    ),
                                    color = DeckTextWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Text(
                            text = "MHz",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = DeckTextWhite.copy(alpha = 0.92f),
                        )
                    }

                    // Clickable frequency number + -/+ micro-steppers + RDS badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onExactFrequencySubmit((clampedFreq - 0.1f).coerceAtLeast(CAR_FM_MIN))
                                }
                                .testTag("car_deck_freq_minus"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 44.dp, height = 34.dp)
                                    .background(DeckPlateMid.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                                    .border(1.dp, DeckBorderLight.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = extra.freqStepDownDesc,
                                    tint = DeckTextWhite,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0A1B31).copy(alpha = 0.85f))
                                .border(1.dp, DeckGlowBlue.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .clickable { showFreqDialog = true }
                                .padding(horizontal = 12.dp)
                                .testTag("car_deck_freq_input_trigger"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.1f MHz", clampedFreq),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = DeckTextWhite,
                            )
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = extra.freqInputTitle,
                                tint = DeckGlowBlue,
                                modifier = Modifier.size(14.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onExactFrequencySubmit((clampedFreq + 0.1f).coerceAtMost(CAR_FM_MAX))
                                }
                                .testTag("car_deck_freq_plus"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 44.dp, height = 34.dp)
                                    .background(DeckPlateMid.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                                    .border(1.dp, DeckBorderLight.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = extra.freqStepUpDesc,
                                    tint = DeckTextWhite,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .border(1.dp, DeckTextWhite.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "RDS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                ),
                                color = DeckTextWhite,
                            )
                        }
                    }

                    // Subtitle line (local station name / ICY track title)
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                        color = DeckTextWhite.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }

                IconButton(
                    onClick = { onExactFrequencySubmit((clampedFreq + 0.1f).coerceAtMost(CAR_FM_MAX)) },
                    modifier = Modifier
                        .size(if (isCompactHeight) 56.dp else 64.dp)
                        .testTag("car_deck_seek_up"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardDoubleArrowRight,
                        contentDescription = extra.freqStepUpDesc,
                        tint = DeckTextWhite,
                        modifier = Modifier.size(if (isCompactHeight) 40.dp else 46.dp),
                    )
                }
            }

            // 3. 2-row x 3-column automotive metallic preset grid (6 buttons per bank, 40 slots total)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 8.dp),
            ) {
                listOf(row1Slots, row2Slots).forEach { rowSlots ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 8.dp),
                    ) {
                        rowSlots.forEach { slot ->
                            if (slot <= MAX_PRESET_SLOTS) {
                                val station = favoritesBySlot[slot]
                                val isActive = station != null && station.uuid == current?.uuid
                                CarPresetButton(
                                    slot = slot,
                                    label = station?.let { formatPresetButtonLabel(it.name) } ?: extra.carPresetEmpty,
                                    isEmpty = station == null,
                                    isActive = isActive,
                                    height = presetHeight,
                                    onClick = {
                                        if (station != null) {
                                            onPlayStation(station)
                                        } else if (current != null) {
                                            onSaveCurrentToSlot(slot)
                                        }
                                    },
                                    onLongClick = {
                                        if (current != null) {
                                            onSaveCurrentToSlot(slot)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("car_preset_slot_$slot"),
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 4. Bottom automotive action toolbar matching the stereo photo
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (isCompactHeight) 4.dp else 6.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF1F3858).copy(alpha = 0.85f),
                                Color(0xFF0A1424).copy(alpha = 0.95f),
                            ),
                        ),
                        shape = RoundedCornerShape(14.dp),
                    )
                    .border(
                        width = 1.dp,
                        color = DeckBorderLight.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(14.dp),
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("car_toolbar_search"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Buscar",
                            tint = DeckTextWhite,
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    IconButton(
                        onClick = onOpenZoneSettings,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("car_toolbar_zone"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sensors,
                            contentDescription = "Zona FM y GPS",
                            tint = DeckTextWhite,
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    IconButton(
                        onClick = onPreviousStation,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("car_toolbar_prev"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = extra.prevPresetDesc,
                            tint = DeckTextWhite,
                            modifier = Modifier.size(30.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { activeBankIndex = (activeBankIndex + 1) % TOTAL_BANKS }
                            .padding(horizontal = 14.dp)
                            .testTag("car_toolbar_band"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = extra.carBandLabel,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                ),
                                color = DeckTextWhite,
                            )
                            Text(
                                text = "FM${activeBankIndex + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = DeckGlowBlue,
                            )
                        }
                    }

                    IconButton(
                        onClick = onNextStation,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("car_toolbar_next"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = extra.nextPresetDesc,
                            tint = DeckTextWhite,
                            modifier = Modifier.size(30.dp),
                        )
                    }

                    IconButton(
                        onClick = onOpenEqualizer,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("car_toolbar_eq"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = extra.quickEqDesc,
                            tint = DeckTextWhite,
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("car_toolbar_settings"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Ajustes",
                            tint = DeckTextWhite,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
        }
    }

    if (showFreqDialog) {
        FrequencyInputDialog(
            initialFrequencyMhz = clampedFreq,
            onDismiss = { showFreqDialog = false },
            onConfirm = { newFreq ->
                showFreqDialog = false
                onExactFrequencySubmit(newFreq)
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CarPresetButton(
    slot: Int,
    label: String,
    isEmpty: Boolean,
    isActive: Boolean,
    height: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(6.dp)
    val bgBrush = if (isActive) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF364860),
                Color(0xFF1D2C42),
                Color(0xFF121C2B),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(DeckPlateTop, DeckPlateMid, DeckPlateBottom),
        )
    }

    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(bgBrush)
            .border(
                width = if (isActive) 1.6.dp else 1.dp,
                color = if (isActive) DeckActiveRed.copy(alpha = 0.85f) else DeckBorderLight.copy(alpha = 0.55f),
                shape = shape,
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Subtle metallic top reflection strip like a real head-unit button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .align(Alignment.TopCenter)
                .background(
                    if (isActive) DeckActiveRed.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.22f),
                ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = slot.toString(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                ),
                color = if (isActive) DeckActiveRed else DeckTextWhite.copy(alpha = 0.9f),
                modifier = Modifier.width(24.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                ),
                color = when {
                    isActive -> DeckActiveRed
                    isEmpty -> DeckTextMuted.copy(alpha = 0.55f)
                    else -> DeckTextWhite
                },
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun formatRdsShortTitle(name: String): String {
    val upper = name.uppercase(Locale.getDefault())
    return when {
        upper.contains("CADENA SER") || upper.startsWith("SER ") || upper.contains(" SER ") -> "SER"
        upper.contains("LOS40 CLASSIC") || upper.contains("LOS 40 CLASSIC") -> "LOS40 CL"
        upper.contains("LOS40") || upper.contains("LOS 40") -> "LOS40"
        upper.contains("EUROPA FM") || upper.contains("EUROPAFM") -> "EUROPAFM"
        upper.contains("ROCK FM") || upper.contains("ROCKFM") -> "ROCK FM"
        upper.contains("MELODIA") || upper.contains("MELODÍA") -> "MELODIA"
        upper.contains("CADENA 100") -> "CAD 100"
        upper.contains("ONDA CERO") -> "ONDACERO"
        upper.contains("CADENA DIAL") -> "DIAL"
        upper.contains("KISS FM") -> "KISS FM"
        upper.contains("CATALUNYA") -> "CATRADIO"
        else -> name.uppercase(Locale.getDefault()).take(10).trim()
    }
}

private fun formatPresetButtonLabel(name: String): String {
    return formatRdsShortTitle(name).take(9)
}

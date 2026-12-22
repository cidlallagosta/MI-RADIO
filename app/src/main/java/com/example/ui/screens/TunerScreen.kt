package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.StayCurrentLandscape
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioChannelMode
import com.example.data.model.RadioStation
import com.example.data.model.ScreenOrientationMode
import com.example.localization.LocalAppStrings
import com.example.localization.LocalExtraStrings
import com.example.ui.components.CarRadioDeck
import com.example.ui.components.EqualizerBars
import com.example.ui.components.FmFrequencyDial
import com.example.ui.components.StationArtwork
import com.example.ui.components.formatCountdownMmSs
import com.example.viewmodel.RadioUiState
import java.util.Locale

@Composable
fun TunerScreen(
    state: RadioUiState,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleFavorite: (RadioStation) -> Unit,
    onDialChange: (Float, Boolean) -> Unit,
    onExactFrequencySubmit: (Float) -> Unit,
    onSaveCurrentToSlot: (Int) -> Unit,
    onOpenCarMode: () -> Unit,
    onExitCarMode: () -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onRetryLoad: () -> Unit,
    onOpenAntennaInfo: () -> Unit,
    onOpenCarSettings: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onSetScreenOrientation: (ScreenOrientationMode) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenHistory: () -> Unit,
    onDismissHandover: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val extra = LocalExtraStrings.current
    val carMode = state.settings.carModeLargeUi
    val current = state.currentStation
    var showOrientationMenu by remember { mutableStateOf(false) }

    if (carMode) {
        CarRadioDeck(
            state = state,
            onTogglePlayPause = onTogglePlayPause,
            onPreviousStation = onPrevious,
            onNextStation = onNext,
            onDialChange = onDialChange,
            onExactFrequencySubmit = onExactFrequencySubmit,
            onPlayStation = onPlayStation,
            onSaveCurrentToSlot = onSaveCurrentToSlot,
            onOpenSearch = onOpenSearch,
            onOpenZoneSettings = onOpenCarSettings,
            onOpenEqualizer = onOpenEqualizer,
            onOpenSettings = onOpenSettings,
            onCycleOrientation = { onSetScreenOrientation(state.settings.screenOrientation.next()) },
            onExitCarMode = onExitCarMode,
            modifier = modifier,
        )
        return
    }

    val dialMarkers = (state.favorites + state.topStations)
        .mapNotNull { it.fmFrequencyMhz }
        .distinct()
    val quickPicks = if (state.favorites.isNotEmpty()) state.favorites.take(12) else state.topStations.take(10)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Atmospheric night-highway hero image softly faded into the background
        Image(
            painter = painterResource(R.drawable.img_radio_horizon_1797617238968),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = if (state.settings.darkThemeEnabled) 0.42f else 0.16f,
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.25f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                            MaterialTheme.colorScheme.background,
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar: Wordmark + Magnifying glass search button, with compact status pills below
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mi RADIO",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val headerZoneStatus = when {
                            state.settings.manualZoneId != null -> "Zona manual • ${state.activeZone.displayName}"
                            state.zoneTracking.detectedProvince != null -> "GPS • ${state.zoneTracking.detectedProvince.name} • AF"
                            state.zoneTracking.isSyncing -> "Buscando GPS… (${state.activeZone.displayName})"
                            state.zoneTracking.hasLocationPermission -> "GPS activo • esperando señal (${state.activeZone.displayName})"
                            else -> "Sin GPS • ${state.activeZone.displayName}"
                        }
                        Text(
                            text = headerZoneStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box {
                            val activeOrientation = state.settings.screenOrientation
                            FilledTonalIconButton(
                                onClick = { showOrientationMenu = true },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = if (activeOrientation == ScreenOrientationMode.AUTO) {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    contentColor = if (activeOrientation == ScreenOrientationMode.AUTO) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    },
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("tuner_orientation_button"),
                            ) {
                                Icon(
                                    imageVector = when (activeOrientation) {
                                        ScreenOrientationMode.AUTO -> Icons.Rounded.ScreenRotation
                                        ScreenOrientationMode.PORTRAIT -> Icons.Rounded.StayCurrentPortrait
                                        ScreenOrientationMode.LANDSCAPE -> Icons.Rounded.StayCurrentLandscape
                                    },
                                    contentDescription = extra.orientationButtonDesc,
                                    modifier = Modifier.size(22.dp),
                                )
                            }

                            DropdownMenu(
                                expanded = showOrientationMenu,
                                onDismissRequest = { showOrientationMenu = false },
                            ) {
                                val options = listOf(
                                    Triple(ScreenOrientationMode.AUTO, extra.orientationAuto, Icons.Rounded.ScreenRotation),
                                    Triple(ScreenOrientationMode.PORTRAIT, extra.orientationPortrait, Icons.Rounded.StayCurrentPortrait),
                                    Triple(ScreenOrientationMode.LANDSCAPE, extra.orientationLandscape, Icons.Rounded.StayCurrentLandscape),
                                )
                                options.forEach { (mode, label, icon) ->
                                    val selected = activeOrientation == mode
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        },
                                        trailingIcon = if (selected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            showOrientationMenu = false
                                            onSetScreenOrientation(mode)
                                        },
                                        modifier = Modifier.testTag("tuner_orientation_option_${mode.name.lowercase()}"),
                                    )
                                }
                            }
                        }

                        // Prominent Modo Coche button (cool secondary/cyan color)
                        FilledTonalIconButton(
                            onClick = onOpenCarMode,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.secondary,
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("tuner_car_mode_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DirectionsCar,
                                contentDescription = extra.carModeButtonDesc,
                                modifier = Modifier.size(24.dp),
                            )
                        }

                        FilledTonalIconButton(
                            onClick = onOpenSearch,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("tuner_search_loupe_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = strings.searchStationDesc,
                                modifier = Modifier.size(24.dp),
                            )
                        }

                        // Unified Settings + Provinces/Car/FM gear button (distinct warm primary color)
                        FilledTonalIconButton(
                            onClick = onOpenSettings,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("tuner_settings_gear_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = strings.settingsContentDesc,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .testTag("antenna_free_badge")
                            .clickable(onClick = onOpenAntennaInfo),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HeadsetOff,
                                contentDescription = "Sin auriculares",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = strings.noHeadphonesBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .testTag("zone_chip_button")
                            .clickable(onClick = onOpenCarSettings),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            val isGpsLocked = state.settings.manualZoneId == null && state.zoneTracking.detectedProvince != null
                            val isManual = state.settings.manualZoneId != null
                            val zoneLabel = if (isManual) {
                                state.activeZone.displayName
                            } else {
                                state.zoneTracking.detectedProvince?.name ?: state.activeZone.displayName
                            }
                            Icon(
                                imageVector = if (isGpsLocked) Icons.Rounded.GpsFixed else Icons.Rounded.LocationOn,
                                contentDescription = "Zona de cobertura FM",
                                tint = when {
                                    isGpsLocked -> MaterialTheme.colorScheme.tertiary
                                    isManual -> MaterialTheme.colorScheme.primary
                                    state.zoneTracking.isSyncing -> MaterialTheme.colorScheme.secondary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = zoneLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Quick EQ pill
                    val eqLabel = buildString {
                        append("EQ • ")
                        append(strings.presetNames[state.activeAudioFx.resolvedPreset] ?: "Flat")
                        if (state.activeAudioFx.resolvedChannelMode == AudioChannelMode.MONO) {
                            append(" • Mono")
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (state.activeAudioFx.eqEnabled) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .testTag("tuner_quick_eq_pill")
                            .clickable(onClick = onOpenEqualizer),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = extra.quickEqDesc,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = eqLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Utility row: Sleep Timer countdown pill + History button
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val remaining = state.sleepTimerRemainingSec
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (remaining != null) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .testTag("tuner_sleep_timer_pill")
                            .clickable(onClick = onOpenSleepTimer),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = extra.sleepTimerDesc,
                                tint = if (remaining != null) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = if (remaining != null) formatCountdownMmSs(remaining) else extra.sleepTimerOff,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (remaining != null) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .testTag("tuner_history_pill")
                            .clickable(onClick = onOpenHistory),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = extra.historyDesc,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = extra.historyTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // AF Handover notification banner (appears when zone changes while driving)
            AnimatedVisibility(
                visible = state.lastHandoverEvent != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                state.lastHandoverEvent?.let { event ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "AF ajustada • ${event.fromZone} → ${event.toZone}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                val freqText = event.newFrequencyMhz?.let {
                                    "Nueva frecuencia local: ${String.format(Locale.US, "%.1f MHz", it)}"
                                } ?: "Mantenemos la señal digital estable en tu nueva zona."
                                Text(
                                    text = freqText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                )
                            }
                            IconButton(onClick = onDismissHandover) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cerrar aviso",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Main RDS Station Name Display Card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = if (state.playback.isPlaying) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        shape = RoundedCornerShape(24.dp),
                    ),
            ) {
                if (current != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(if (carMode) 20.dp else 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StationArtwork(
                                faviconUrl = current.faviconUrl,
                                stationName = current.name,
                                cornerRadius = 18.dp,
                                highlightBorder = state.playback.isPlaying,
                                modifier = Modifier.size(if (carMode) 82.dp else 72.dp),
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = when {
                                            state.playback.isReconnecting -> MaterialTheme.colorScheme.errorContainer
                                            state.playback.isPlaying -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                    ) {
                                        Text(
                                            text = when {
                                                state.playback.isReconnecting -> String.format(
                                                    extra.reconnectingFormat,
                                                    state.playback.reconnectAttempt,
                                                    state.playback.maxReconnectAttempts,
                                                )
                                                state.playback.isBuffering -> extra.bufferingLabel
                                                state.playback.isPlaying -> extra.liveSignalLabel.uppercase()
                                                else -> extra.pausedLabel.uppercase()
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                state.playback.isReconnecting -> MaterialTheme.colorScheme.onErrorContainer
                                                state.playback.isPlaying -> MaterialTheme.colorScheme.onPrimaryContainer
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }

                                    current.presetSlot?.let { slot ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.tertiaryContainer,
                                        ) {
                                            Text(
                                                text = "MEM #${slot.toString().padStart(2, '0')}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }

                                // Huge prominent station name (RDS primary display)
                                Text(
                                    text = current.name,
                                    style = if (carMode) {
                                        MaterialTheme.typography.displayMedium
                                    } else {
                                        MaterialTheme.typography.headlineLarge
                                    },
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Live RDS / ICY title & equalizer row
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                EqualizerBars(
                                    isPlaying = state.playback.isPlaying && !state.playback.isBuffering,
                                    height = 18.dp,
                                    barColor = if (state.playback.isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = state.playback.liveIcyTitle
                                            ?: current.primaryGenre,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = buildString {
                                            append(current.displayFrequencyWithUnit)
                                            append(" • ")
                                            append(current.qualityLabel)
                                            if (current.state.isNotBlank()) {
                                                append(" • ")
                                                append(current.state)
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleFavorite(current) },
                                    modifier = Modifier.testTag("tuner_favorite_button"),
                                ) {
                                    Icon(
                                        imageVector = if (state.isCurrentFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = if (state.isCurrentFavorite) "Quitar de favoritas" else "Guardar en favoritas",
                                        tint = if (state.isCurrentFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                        }
                    }
                } else if (state.isLoadingStations) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "Buscando emisoras FM en directo…",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Conectando sin necesidad de auriculares",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = state.stationLoadError ?: "Selecciona una emisora para empezar",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onRetryLoad, modifier = Modifier.testTag("retry_load_button")) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reintentar")
                            }
                            TextButton(onClick = onOpenExplore) {
                                Text("Ver emisoras")
                            }
                        }
                    }
                }
            }

            // Playback error inline alert
            AnimatedVisibility(visible = state.playback.errorMessage != null) {
                state.playback.errorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = onClearError) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cerrar error",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Interactive FM Frequency Dial (with direct click-to-type frequency & -/+ buttons)
            FmFrequencyDial(
                frequencyMhz = state.dialFrequencyMhz,
                stationMarkers = dialMarkers,
                onFrequencyChange = onDialChange,
                onExactFrequencySubmit = onExactFrequencySubmit,
            )

            // Large Automotive-Grade Transport Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(
                    onClick = onStop,
                    enabled = state.playback.isPlaying || state.playback.isBuffering,
                    modifier = Modifier
                        .size(if (carMode) 56.dp else 48.dp)
                        .testTag("tuner_stop_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "Detener emisión",
                        modifier = Modifier.size(24.dp),
                    )
                }

                FilledTonalIconButton(
                    onClick = onPrevious,
                    modifier = Modifier
                        .size(if (carMode) 64.dp else 54.dp)
                        .testTag("tuner_prev_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Emisora anterior",
                        modifier = Modifier.size(32.dp),
                    )
                }

                FilledIconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(if (carMode) 84.dp else 72.dp)
                        .testTag("tuner_play_pause_button"),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    if (state.playback.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(
                            imageVector = if (state.playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.playback.isPlaying) "Pausar" else "Reproducir",
                            modifier = Modifier.size(if (carMode) 44.dp else 38.dp),
                        )
                    }
                }

                FilledTonalIconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(if (carMode) 64.dp else 54.dp)
                        .testTag("tuner_next_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Siguiente emisora",
                        modifier = Modifier.size(32.dp),
                    )
                }

                FilledTonalIconButton(
                    onClick = { current?.let(onToggleFavorite) },
                    enabled = current != null,
                    modifier = Modifier
                        .size(if (carMode) 56.dp else 48.dp)
                        .testTag("tuner_heart_action"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (state.isCurrentFavorite) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (state.isCurrentFavorite) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    ),
                ) {
                    Icon(
                        imageVector = if (state.isCurrentFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (state.isCurrentFavorite) extra.favoriteRemoveDesc else extra.favoriteAddDesc,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            // Quick Preset Buttons Strip (like a car head-unit memory row)
            if (quickPicks.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (state.favorites.isNotEmpty()) {
                                "Memorias rápidas (${state.favoriteCount}/40)"
                            } else {
                                "Emisoras destacadas en ${state.activeZone.displayName}"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        TextButton(onClick = onOpenExplore) {
                            Text("Ver todas")
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(end = 8.dp),
                    ) {
                        items(quickPicks, key = { it.uuid }) { station ->
                            val isSelected = station.uuid == current?.uuid
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                modifier = Modifier
                                    .width(if (carMode) 156.dp else 138.dp)
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onPlayStation(station) },
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = station.presetSlot?.let {
                                                "#${it.toString().padStart(2, '0')}"
                                            } ?: "FM",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                        )
                                        Text(
                                            text = station.displayFrequency,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = station.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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

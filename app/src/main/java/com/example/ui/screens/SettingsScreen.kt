package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.StayCurrentLandscape
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.AudioChannelMode
import com.example.data.model.AutoEqProfile
import com.example.data.model.EqBandMode
import com.example.data.model.FmZone
import com.example.data.model.PlaybackSourceMode
import com.example.data.model.ScreenOrientationMode
import com.example.data.model.SpanishProvince
import com.example.localization.LocalAppStrings
import com.example.localization.LocalExtraStrings
import com.example.ui.components.SettingsAppUpdatesCard
import com.example.ui.components.SettingsCrashReportsCard
import com.example.ui.components.SettingsProvinceAndFmCard
import com.example.viewmodel.RadioUiState
import java.util.Locale

@Composable
fun SettingsScreen(
    state: RadioUiState,
    onBack: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSetChannelMode: (AudioChannelMode) -> Unit,
    onSetScreenOrientation: (ScreenOrientationMode) -> Unit,
    onOpenEqualizer: () -> Unit,
    onSetCarMode: (Boolean) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetAutoResume: (Boolean) -> Unit,
    onSetAutoAfFollow: (Boolean) -> Unit,
    onSelectManualZone: (FmZone?) -> Unit,
    onPinProvince: (SpanishProvince) -> Unit,
    onLocationPermissionResult: (Boolean) -> Unit,
    onSyncGpsNow: () -> Unit,
    onSetSourceMode: (PlaybackSourceMode) -> Unit,
    onRefreshHardware: () -> Unit,
    onOpenAntennaInfo: () -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onSaveUpdateRepoSlug: (String) -> Unit,
    onCheckUpdatesNow: (String) -> Unit,
    onUpdateNow: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val extra = LocalExtraStrings.current
    val fx = state.activeAudioFx
    val channelMode = fx.resolvedChannelMode
    val deviceLocaleName = Locale.getDefault().displayLanguage.replaceFirstChar { it.uppercase() }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header with Back arrow
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("settings_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = strings.backContentDesc,
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column {
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = strings.settingsSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Card 1: Audio Output (Estéreo / Mono)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (channelMode == AudioChannelMode.STEREO) {
                            Icons.Rounded.SurroundSound
                        } else {
                            Icons.Rounded.Hearing
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.audioOutputTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = strings.audioOutputSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ChannelSegmentButton(
                            selected = channelMode == AudioChannelMode.STEREO,
                            label = strings.stereoLabel,
                            onClick = { onSetChannelMode(AudioChannelMode.STEREO) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("audio_mode_stereo_button"),
                        )
                        ChannelSegmentButton(
                            selected = channelMode == AudioChannelMode.MONO,
                            label = strings.monoLabel,
                            onClick = { onSetChannelMode(AudioChannelMode.MONO) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("audio_mode_mono_button"),
                        )
                    }
                }

                Text(
                    text = if (channelMode == AudioChannelMode.MONO) strings.monoHint else strings.stereoHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }

        // Card 2: Equalizer & Audio Studio Entry Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (fx.eqEnabled) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = RoundedCornerShape(20.dp),
                ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.equalizerSectionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = strings.equalizerSectionSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (fx.eqEnabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ) {
                        Text(
                            text = if (fx.eqEnabled) strings.activeLabel else strings.inactiveLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (fx.eqEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                // Live summary chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val modeText = when (fx.resolvedBandMode) {
                        EqBandMode.BANDS_5 -> strings.eqMode5Bands
                        EqBandMode.BANDS_10 -> strings.eqMode10Bands
                        EqBandMode.PARAMETRIC -> strings.eqModeParametric
                    }
                    val presetText = strings.presetNames[fx.resolvedPreset] ?: "Plano"
                    SummaryPill(text = modeText)
                    SummaryPill(text = presetText)
                    if (fx.bassBoostPercent > 0) {
                        SummaryPill(text = "Bass ${fx.bassBoostPercent}%")
                    }
                    if (fx.resolvedAutoEq != AutoEqProfile.NONE) {
                        SummaryPill(text = "AutoEQ")
                    }
                }

                Button(
                    onClick = onOpenEqualizer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_equalizer_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.equalizerOpenButton)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Card 3: App Language Selector (Español, Català, Euskara, Galego, Sistema Android)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(bottom = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                    Column {
                        Text(
                            text = strings.languageSectionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = strings.languageSectionSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                val languageOrder = listOf(
                    AppLanguage.SPANISH,
                    AppLanguage.CATALAN,
                    AppLanguage.BASQUE,
                    AppLanguage.GALICIAN,
                    AppLanguage.SYSTEM,
                )

                languageOrder.forEachIndexed { idx, lang ->
                    val selected = state.settings.appLanguage == lang
                    val displayLabel = if (lang == AppLanguage.SYSTEM) {
                        strings.languageSystemOption
                    } else {
                        lang.nativeName
                    }
                    val subtitle = when (lang) {
                        AppLanguage.SYSTEM -> "${strings.languageSystemHint} ($deviceLocaleName)"
                        AppLanguage.SPANISH -> "Castellano"
                        AppLanguage.CATALAN -> "Català"
                        AppLanguage.BASQUE -> "Euskara"
                        AppLanguage.GALICIAN -> "Galego"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectLanguage(lang) }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("lang_option_${lang.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectLanguage(lang) },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayLabel,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    if (idx < languageOrder.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    }
                }
            }
        }

        // Card 4: Screen Orientation (Automática / Vertical / Horizontal)
        val orientationMode = state.settings.screenOrientation
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = when (orientationMode) {
                            ScreenOrientationMode.AUTO -> Icons.Rounded.ScreenRotation
                            ScreenOrientationMode.PORTRAIT -> Icons.Rounded.StayCurrentPortrait
                            ScreenOrientationMode.LANDSCAPE -> Icons.Rounded.StayCurrentLandscape
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = extra.orientationTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = extra.orientationSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ChannelSegmentButton(
                            selected = orientationMode == ScreenOrientationMode.AUTO,
                            label = extra.orientationAuto,
                            onClick = { onSetScreenOrientation(ScreenOrientationMode.AUTO) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("orientation_mode_auto_button"),
                        )
                        ChannelSegmentButton(
                            selected = orientationMode == ScreenOrientationMode.PORTRAIT,
                            label = extra.orientationPortrait,
                            onClick = { onSetScreenOrientation(ScreenOrientationMode.PORTRAIT) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("orientation_mode_portrait_button"),
                        )
                        ChannelSegmentButton(
                            selected = orientationMode == ScreenOrientationMode.LANDSCAPE,
                            label = extra.orientationLandscape,
                            onClick = { onSetScreenOrientation(ScreenOrientationMode.LANDSCAPE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("orientation_mode_landscape_button"),
                        )
                    }
                }

                Text(
                    text = when (orientationMode) {
                        ScreenOrientationMode.AUTO -> extra.orientationAutoHint
                        ScreenOrientationMode.PORTRAIT -> extra.orientationPortraitHint
                        ScreenOrientationMode.LANDSCAPE -> extra.orientationLandscapeHint
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }

        // Card 5: Display & Driving Preferences
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = strings.drivingSectionTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsCar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = strings.carModeLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = strings.carModeSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = state.settings.carModeLargeUi,
                        onCheckedChange = onSetCarMode,
                        modifier = Modifier.testTag("settings_switch_car_mode"),
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DarkMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Column {
                            Text(
                                text = strings.darkThemeLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = strings.darkThemeSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = state.settings.darkThemeEnabled,
                        onCheckedChange = onSetDarkTheme,
                        modifier = Modifier.testTag("settings_switch_dark_theme"),
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                        Column {
                            Text(
                                text = extra.autoResumeTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = extra.autoResumeSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = state.settings.autoResumeEnabled,
                        onCheckedChange = onSetAutoResume,
                        modifier = Modifier.testTag("settings_switch_auto_resume"),
                    )
                }
            }
        }

        // Card 6: Unified Provinces (52), GPS AF & FM Hardware Diagnostics
        SettingsProvinceAndFmCard(
            state = state,
            onSetAutoAfFollow = onSetAutoAfFollow,
            onSelectManualZone = onSelectManualZone,
            onPinProvince = onPinProvince,
            onLocationPermissionResult = onLocationPermissionResult,
            onSyncGpsNow = onSyncGpsNow,
            onSetSourceMode = onSetSourceMode,
            onRefreshHardware = onRefreshHardware,
            onOpenAntennaInfo = onOpenAntennaInfo,
        )

        // Card 7: App Updates (toggle + GitHub Releases / Actions APK download)
        SettingsAppUpdatesCard(
            autoCheckEnabled = state.settings.autoCheckUpdatesEnabled,
            repoSlug = state.settings.updateRepoSlug,
            updateState = state.updateCheckState,
            onToggleAutoCheck = onToggleAutoCheckUpdates,
            onSaveRepoSlug = onSaveUpdateRepoSlug,
            onCheckNow = onCheckUpdatesNow,
            onUpdateNow = onUpdateNow,
        )

        // Card 8: Local Crash Reporting & GitHub Issue / Chat Forwarding
        SettingsCrashReportsCard(
            repoSlug = state.settings.updateRepoSlug,
            onShowMessage = onShowMessage,
        )
    }
}

@Composable
private fun ChannelSegmentButton(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun SummaryPill(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

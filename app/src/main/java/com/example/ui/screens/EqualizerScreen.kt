package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.AudioEngineBridge
import com.example.data.model.AudioFxConfig
import com.example.data.model.AudioHardwareCapabilities
import com.example.data.model.AutoEqParser
import com.example.data.model.AutoEqProfile
import com.example.data.model.EQ_INDICES_5
import com.example.data.model.EQ_LABELS_10
import com.example.data.model.EQ_LABELS_5
import com.example.data.model.EqBandMode
import com.example.data.model.EqPreset
import com.example.data.model.ParametricBand
import com.example.data.model.RadioStation
import com.example.data.model.SavedEqProfile
import com.example.localization.LocalAppStrings
import com.example.localization.LocalExtraStrings
import com.example.ui.components.EqFrequencyCurve
import com.example.ui.components.VuMeterBar
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EqualizerScreen(
    config: AudioFxConfig,
    savedProfiles: List<SavedEqProfile>,
    capabilities: AudioHardwareCapabilities,
    currentStation: RadioStation?,
    stationHasOverride: Boolean,
    onBack: () -> Unit,
    onUpdateConfig: (AudioFxConfig) -> Unit,
    onSaveProfile: (String) -> Unit,
    onApplyProfile: (SavedEqProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onSaveStationOverride: () -> Unit,
    onClearStationOverride: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val extra = LocalExtraStrings.current
    val context = LocalContext.current
    val meterLevels by AudioEngineBridge.meterLevels.collectAsStateWithLifecycle()
    var showSaveDialog by remember { mutableStateOf(false) }
    var newProfileName by remember { mutableStateOf("") }

    val importAutoEqLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val parsed = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()?.let { AutoEqParser.parseToTenBandDb(it) }

        if (parsed != null) {
            val fileName = uri.lastPathSegment?.substringAfterLast('/')?.take(28) ?: "AutoEQ"
            onUpdateConfig(
                config.copy(
                    autoEqProfileId = AutoEqProfile.IMPORTED.id,
                    importedAutoEqName = fileName,
                    importedAutoEqGains10 = parsed,
                ),
            )
            onShowMessage(strings.eqImportSuccess)
        } else {
            onShowMessage(strings.eqImportError)
        }
    }

    BackHandler(onBack = onBack)

    val effectiveCurve = config.effectiveTenBandDb()
    val bandMode = config.resolvedBandMode

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header with Back, Title, Reset & Master Switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("eq_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = strings.backContentDesc,
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.eqScreenTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = if (capabilities.hasDynamicsProcessing || capabilities.hasNativeEqualizer) {
                        strings.eqEngineActiveLabel
                    } else {
                        strings.eqEngineFallbackLabel
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            IconButton(
                onClick = {
                    onUpdateConfig(
                        config.copy(
                            activePresetId = EqPreset.FLAT.id,
                            gains10 = EqPreset.FLAT.gains10,
                            bassBoostPercent = 0,
                            virtualizerPercent = 0,
                            preampDb = 0f,
                            autoEqProfileId = AutoEqProfile.NONE.id,
                        ),
                    )
                },
                modifier = Modifier.testTag("eq_reset_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = strings.eqResetButton,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = config.eqEnabled,
                onCheckedChange = { onUpdateConfig(config.copy(eqEnabled = it)) },
                modifier = Modifier.testTag("eq_master_switch"),
            )
        }

        // Live Frequency Response Curve Card
        EqFrequencyCurve(
            gains10 = effectiveCurve,
            bassBoostPercent = config.bassBoostPercent,
            enabled = config.eqEnabled,
        )

        // Real-time L/R Stereo VU Meter driven by PCM frames
        VuMeterBar(
            levels = meterLevels,
            channelMode = config.resolvedChannelMode,
        )

        // Per-station Audio Memory Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (stationHasOverride) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Radio,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = extra.stationMemoryTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when {
                                currentStation == null -> extra.stationMemoryNoStation
                                stationHasOverride -> String.format(extra.stationMemoryActiveFormat, currentStation.name)
                                else -> extra.stationMemorySubtitle
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (currentStation != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onSaveStationOverride,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("eq_save_station_override"),
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = extra.stationMemorySaveButton,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (stationHasOverride) {
                            TextButton(
                                onClick = onClearStationOverride,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("eq_clear_station_override"),
                            ) {
                                Icon(Icons.Rounded.BookmarkRemove, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(extra.stationMemoryClearButton)
                            }
                        }
                    }
                }
            }
        }

        // Mode Switcher: 5 bandas | 10 bandas | Paramétrico
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                EqModePill(
                    selected = bandMode == EqBandMode.BANDS_5,
                    label = strings.eqMode5Bands,
                    onClick = { onUpdateConfig(config.copy(bandMode = EqBandMode.BANDS_5.name)) },
                    modifier = Modifier.weight(1f).testTag("eq_mode_5"),
                )
                EqModePill(
                    selected = bandMode == EqBandMode.BANDS_10,
                    label = strings.eqMode10Bands,
                    onClick = { onUpdateConfig(config.copy(bandMode = EqBandMode.BANDS_10.name)) },
                    modifier = Modifier.weight(1f).testTag("eq_mode_10"),
                )
                EqModePill(
                    selected = bandMode == EqBandMode.PARAMETRIC,
                    label = strings.eqModeParametric,
                    onClick = { onUpdateConfig(config.copy(bandMode = EqBandMode.PARAMETRIC.name)) },
                    modifier = Modifier.weight(1f).testTag("eq_mode_param"),
                )
            }
        }

        // Band Sliders Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (bandMode) {
                    EqBandMode.BANDS_5 -> {
                        EQ_INDICES_5.forEachIndexed { visualIdx, targetIdx ->
                            val currentVal = config.gains10.getOrElse(targetIdx) { 0f }
                            EqBandSliderRow(
                                label = EQ_LABELS_5[visualIdx],
                                valueDb = currentVal,
                                enabled = config.eqEnabled,
                                onValueChange = { newDb ->
                                    val updated = config.gains10.toMutableList()
                                    while (updated.size < 10) updated.add(0f)
                                    updated[targetIdx] = newDb
                                    // Smoothly mirror neighbors so 5-band curve feels musical
                                    if (targetIdx > 0) updated[targetIdx - 1] = (newDb + updated.getOrElse(targetIdx - 2) { 0f }) * 0.5f
                                    onUpdateConfig(
                                        config.copy(
                                            gains10 = updated,
                                            activePresetId = EqPreset.CUSTOM.id,
                                        ),
                                    )
                                },
                            )
                        }
                    }

                    EqBandMode.BANDS_10 -> {
                        EQ_LABELS_10.forEachIndexed { idx, label ->
                            val currentVal = config.gains10.getOrElse(idx) { 0f }
                            EqBandSliderRow(
                                label = if (label.endsWith("k")) label else "${label}Hz",
                                valueDb = currentVal,
                                enabled = config.eqEnabled,
                                onValueChange = { newDb ->
                                    val updated = config.gains10.toMutableList()
                                    while (updated.size < 10) updated.add(0f)
                                    updated[idx] = newDb
                                    onUpdateConfig(
                                        config.copy(
                                            gains10 = updated,
                                            activePresetId = EqPreset.CUSTOM.id,
                                        ),
                                    )
                                },
                            )
                        }
                    }

                    EqBandMode.PARAMETRIC -> {
                        val bandNames = listOf(strings.eqParamLow, strings.eqParamMid, strings.eqParamHigh)
                        config.parametricBands.forEachIndexed { idx, band ->
                            ParametricBandCard(
                                title = bandNames.getOrElse(idx) { "Banda ${idx + 1}" },
                                band = band,
                                enabled = config.eqEnabled,
                                freqLabel = strings.eqParamFreqLabel,
                                gainLabel = strings.eqParamGainLabel,
                                qLabel = strings.eqParamQLabel,
                                onBandChange = { updatedBand ->
                                    val nextBands = config.parametricBands.toMutableList()
                                    nextBands[idx] = updatedBand
                                    onUpdateConfig(
                                        config.copy(
                                            parametricBands = nextBands,
                                            activePresetId = EqPreset.CUSTOM.id,
                                        ),
                                    )
                                },
                            )
                            if (idx < config.parametricBands.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }

        // Presets & Custom Saved Profiles Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.eqPresetsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(
                        onClick = { showSaveDialog = true },
                        modifier = Modifier.testTag("eq_save_profile_button"),
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.eqSaveProfile)
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EqPreset.entries.filter { it != EqPreset.CUSTOM }.forEach { preset ->
                        FilterChip(
                            selected = config.resolvedPreset == preset,
                            onClick = {
                                onUpdateConfig(
                                    config.copy(
                                        activePresetId = preset.id,
                                        gains10 = preset.gains10,
                                        bandMode = if (config.resolvedBandMode == EqBandMode.PARAMETRIC) {
                                            EqBandMode.BANDS_10.name
                                        } else {
                                            config.bandMode
                                        },
                                    ),
                                )
                            },
                            label = { Text(strings.presetNames[preset] ?: preset.id) },
                        )
                    }
                }

                if (savedProfiles.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = strings.eqSavedProfilesTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    savedProfiles.forEach { profile ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { onApplyProfile(profile) }
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onDeleteProfile(profile.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = profile.name,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bass Boost & 3D Virtualizer Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Bass Boost
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.eqBassBoostTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${config.bassBoostPercent}%",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (config.bassBoostPercent > 75) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        )
                    }
                    Slider(
                        value = config.bassBoostPercent.toFloat(),
                        onValueChange = { onUpdateConfig(config.copy(bassBoostPercent = it.roundToInt())) },
                        valueRange = 0f..100f,
                        enabled = config.eqEnabled,
                        modifier = Modifier.testTag("eq_bass_boost_slider"),
                    )
                    if (config.bassBoostPercent > 75 && config.eqEnabled) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = strings.eqBassDistortionWarning,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Virtualizer / Spatial 3D
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SpatialAudio,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Column {
                                Text(
                                    text = strings.eqVirtualizerTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = strings.eqVirtualizerSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = "${config.virtualizerPercent}%",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Slider(
                        value = config.virtualizerPercent.toFloat(),
                        onValueChange = { onUpdateConfig(config.copy(virtualizerPercent = it.roundToInt())) },
                        valueRange = 0f..100f,
                        enabled = config.eqEnabled,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.secondary,
                        ),
                        modifier = Modifier.testTag("eq_virtualizer_slider"),
                    )
                }
            }
        }

        // Preamp Volume Booster & Peak Limiter Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text(
                                    text = strings.eqPreampTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = strings.eqPreampSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = String.format(Locale.US, "+%.1f dB", config.preampDb),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = config.preampDb,
                        onValueChange = { onUpdateConfig(config.copy(preampDb = it)) },
                        valueRange = 0f..10f,
                        enabled = config.eqEnabled,
                        modifier = Modifier.testTag("eq_preamp_slider"),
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
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                        Column {
                            Text(
                                text = strings.eqLimiterTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = strings.eqLimiterSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = config.limiterEnabled,
                        onCheckedChange = { onUpdateConfig(config.copy(limiterEnabled = it)) },
                        modifier = Modifier.testTag("eq_limiter_switch"),
                    )
                }
            }
        }

        // AutoEQ / Headphone Profiles Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Column {
                        Text(
                            text = strings.eqAutoEqTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = strings.eqAutoEqSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AutoEqProfile.entries
                        .filter { it != AutoEqProfile.IMPORTED || config.importedAutoEqGains10 != null }
                        .forEach { profile ->
                            val label = if (profile == AutoEqProfile.IMPORTED && !config.importedAutoEqName.isNullOrBlank()) {
                                config.importedAutoEqName
                            } else {
                                strings.autoEqNames[profile] ?: profile.id
                            }
                            FilterChip(
                                selected = config.resolvedAutoEq == profile,
                                onClick = {
                                    onUpdateConfig(config.copy(autoEqProfileId = profile.id))
                                },
                                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                }

                OutlinedButton(
                    onClick = { importAutoEqLauncher.launch(arrayOf("text/plain", "*/*")) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("eq_import_autoeq_button"),
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.eqImportCurveButton)
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(strings.eqSaveDialogTitle) },
            text = {
                OutlinedTextField(
                    value = newProfileName,
                    onValueChange = { newProfileName = it },
                    placeholder = { Text(strings.eqSaveDialogPlaceholder) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("eq_profile_name_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newProfileName.trim()
                        if (trimmed.isNotEmpty()) {
                            onSaveProfile(trimmed)
                            newProfileName = ""
                            showSaveDialog = false
                        }
                    },
                ) {
                    Text(strings.eqSaveButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text(strings.eqCancelButton)
                }
            },
        )
    }
}

@Composable
private fun EqModePill(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EqBandSliderRow(
    label: String,
    valueDb: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(52.dp),
        )
        Slider(
            value = valueDb,
            onValueChange = onValueChange,
            valueRange = -12f..12f,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = String.format(Locale.US, "%+.1f", valueDb),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            modifier = Modifier.width(42.dp),
        )
    }
}

@Composable
private fun ParametricBandCard(
    title: String,
    band: ParametricBand,
    enabled: Boolean,
    freqLabel: String,
    gainLabel: String,
    qLabel: String,
    onBandChange: (ParametricBand) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "$freqLabel: ${band.frequencyHz.roundToInt()} Hz",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(126.dp),
            )
            Slider(
                value = band.frequencyHz,
                onValueChange = { onBandChange(band.copy(frequencyHz = it)) },
                valueRange = 40f..16000f,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = String.format(Locale.US, "%s: %+.1f dB", gainLabel, band.gainDb),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(126.dp),
            )
            Slider(
                value = band.gainDb,
                onValueChange = { onBandChange(band.copy(gainDb = it)) },
                valueRange = -12f..12f,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = String.format(Locale.US, "%s: %.1f", qLabel, band.qFactor),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(126.dp),
            )
            Slider(
                value = band.qFactor,
                onValueChange = { onBandChange(band.copy(qFactor = it)) },
                valueRange = 0.5f..4.0f,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

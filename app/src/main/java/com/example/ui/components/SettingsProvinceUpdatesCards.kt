package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.LocationSearching
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.BuildConfig
import com.example.data.model.FmRegionalDirectory
import com.example.data.model.FmZone
import com.example.data.model.PlaybackSourceMode
import com.example.data.model.SpanishProvince
import com.example.data.model.SpanishProvincesDirectory
import com.example.localization.LocalExtraStrings
import com.example.viewmodel.RadioUiState
import com.example.viewmodel.UpdateCheckState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsProvinceAndFmCard(
    state: RadioUiState,
    onSetAutoAfFollow: (Boolean) -> Unit,
    onSelectManualZone: (FmZone?) -> Unit,
    onPinProvince: (SpanishProvince) -> Unit,
    onLocationPermissionResult: (Boolean) -> Unit,
    onSyncGpsNow: () -> Unit,
    onSetSourceMode: (PlaybackSourceMode) -> Unit,
    onRefreshHardware: () -> Unit,
    onOpenAntennaInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extra = LocalExtraStrings.current
    val context = LocalContext.current
    var showProvincePicker by remember { mutableStateOf(false) }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { results ->
            val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            onLocationPermissionResult(granted)
        },
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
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
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = extra.settingsCarFmTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = extra.settingsCarFmSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // GPS AF Auto-handover switch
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
                        imageVector = Icons.Rounded.GpsFixed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Column {
                        Text(
                            text = extra.carGpsAfToggleTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = extra.carGpsAfToggleSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = state.settings.autoAfFollowEnabled,
                    onCheckedChange = onSetAutoAfFollow,
                    modifier = Modifier.testTag("settings_switch_auto_af"),
                )
            }

            // Current active province / repeater status banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.zoneTracking.isSyncing && state.settings.manualZoneId == null) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    } else {
                        Icon(
                            imageVector = when {
                                state.settings.manualZoneId != null -> Icons.Rounded.LocationOn
                                state.zoneTracking.detectedProvince != null -> Icons.Rounded.GpsFixed
                                else -> Icons.Rounded.LocationSearching
                            },
                            contentDescription = null,
                            tint = when {
                                state.settings.manualZoneId != null -> MaterialTheme.colorScheme.primary
                                state.zoneTracking.detectedProvince != null -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val detectedProvince = state.zoneTracking.detectedProvince
                        val statusText = when {
                            state.settings.manualZoneId != null -> String.format(
                                extra.carGpsRepeaterFormat,
                                "${state.activeZone.displayName} (${state.activeZone.province})",
                            )
                            state.zoneTracking.isSyncing -> "Buscando señal GPS real…"
                            detectedProvince != null -> state.zoneTracking.statusMessage
                            else -> state.zoneTracking.statusMessage
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Primary buttons: 52 provinces selector + GPS permission / Sync now + Reset GPS
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { showProvincePicker = true },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_open_province_picker"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(extra.settingsProvincePickerButton)
                }

                OutlinedButton(
                    onClick = {
                        if (!state.zoneTracking.hasLocationPermission) {
                            locationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        } else {
                            onSyncGpsNow()
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_request_location_button"),
                ) {
                    Icon(
                        imageVector = if (state.zoneTracking.hasLocationPermission) {
                            Icons.Rounded.GpsFixed
                        } else {
                            Icons.Rounded.LocationSearching
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        when {
                            !state.zoneTracking.hasLocationPermission -> extra.carGpsActivateButton
                            state.zoneTracking.isSyncing -> "Sincronizando…"
                            else -> "Sincronizar GPS"
                        },
                    )
                }

                if (state.zoneTracking.hasLocationPermission && !state.zoneTracking.hasFinePermission) {
                    TextButton(
                        onClick = {
                            locationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_upgrade_fine_gps_button"),
                    ) {
                        Text("Usar preciso")
                    }
                }

                if (state.zoneTracking.hasLocationPermission && !state.zoneTracking.isSystemLocationEnabled) {
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_open_location_system_button"),
                    ) {
                        Text("Abrir ubicación")
                    }
                }

                if (state.settings.manualZoneId != null) {
                    TextButton(
                        onClick = { onSelectManualZone(null) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(extra.settingsProvinceUseGps)
                    }
                }
            }

            // Quick chips for major FM repeater zones
            Text(
                text = extra.carManualZoneTitle,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FmRegionalDirectory.zones.forEach { zone ->
                    val selected = state.activeZone.id == zone.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectManualZone(zone) },
                        label = { Text(zone.displayName) },
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Antenna-Free FM source mode & device diagnostics
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.HeadsetOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = extra.carSourceModeTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = state.settings.sourceMode.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PlaybackSourceMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.settings.sourceMode == mode,
                        onClick = { onSetSourceMode(mode) },
                        label = { Text(mode.shortLabel) },
                    )
                }
            }

            state.hardwareReport?.let { report ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = report.summaryText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = report.recommendationText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onRefreshHardware,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Comprobar")
                }
                TextButton(
                    onClick = onOpenAntennaInfo,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(extra.carHardwareButton)
                }
            }
        }
    }

    if (showProvincePicker) {
        ProvincePickerDialog(
            activeZone = state.activeZone,
            onDismiss = { showProvincePicker = false },
            onSelectProvince = { province ->
                showProvincePicker = false
                onPinProvince(province)
            },
        )
    }
}

@Composable
private fun ProvincePickerDialog(
    activeZone: FmZone,
    onDismiss: () -> Unit,
    onSelectProvince: (SpanishProvince) -> Unit,
) {
    val extra = LocalExtraStrings.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        val norm = SpanishProvincesDirectory.normalize(query)
        if (norm.isBlank()) {
            SpanishProvincesDirectory.allProvinces
        } else {
            SpanishProvincesDirectory.allProvinces.filter { p ->
                SpanishProvincesDirectory.normalize(p.name).contains(norm) ||
                    SpanishProvincesDirectory.normalize(p.community).contains(norm)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = extra.settingsProvinceDialogTitle,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(extra.provinceFilterHint) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_province_search_field"),
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                ) {
                    items(filtered, key = { it.id }) { province ->
                        val nearest = remember(province) {
                            FmRegionalDirectory.findNearestZone(province.latitude, province.longitude)
                        }
                        val selected = nearest.id == activeZone.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectProvince(province) }
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                                .testTag("settings_province_item_${province.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = province.name,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${province.community} • FM ${nearest.displayName}",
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
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(extra.closeLabel)
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsAppUpdatesCard(
    autoCheckEnabled: Boolean,
    repoSlug: String,
    updateState: UpdateCheckState,
    onToggleAutoCheck: (Boolean) -> Unit,
    onSaveRepoSlug: (String) -> Unit,
    onCheckNow: (String) -> Unit,
    onUpdateNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extra = LocalExtraStrings.current
    val context = LocalContext.current
    var editableSlug by remember(repoSlug) { mutableStateOf(repoSlug) }

    val openUrl: (String) -> Unit = { url ->
        if (url.startsWith("https://")) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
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
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = extra.settingsUpdatesTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = String.format(extra.settingsUpdatesCurrentVersionFormat, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = extra.settingsUpdatesToggleTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = extra.settingsUpdatesToggleSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = autoCheckEnabled,
                    onCheckedChange = onToggleAutoCheck,
                    modifier = Modifier.testTag("settings_switch_auto_updates"),
                )
            }

            OutlinedTextField(
                value = editableSlug,
                onValueChange = { editableSlug = it.trim() },
                label = { Text(extra.settingsUpdatesRepoLabel) },
                placeholder = { Text(extra.settingsUpdatesRepoHint) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_updates_repo_input"),
            )

            // Status message from real update check
            when (updateState) {
                UpdateCheckState.Idle -> Unit
                UpdateCheckState.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            text = extra.settingsUpdatesChecking,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                UpdateCheckState.MissingRepo -> {
                    Text(
                        text = extra.settingsUpdatesMissingRepo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                UpdateCheckState.UpToDate -> {
                    Text(
                        text = extra.settingsUpdatesUpToDate,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                is UpdateCheckState.UpdateAvailable -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = String.format(extra.settingsUpdatesAvailableFormat, updateState.latestTag),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = onUpdateNow,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_update_now_button"),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Actualizar ahora")
                            }
                        }
                    }
                }
                UpdateCheckState.Error -> {
                    Text(
                        text = extra.settingsUpdatesError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        onSaveRepoSlug(editableSlug)
                        onCheckNow(editableSlug)
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_check_updates_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(extra.settingsUpdatesCheckButton)
                }

                val cleanSlug = editableSlug.trim().removePrefix("https://github.com/").trim('/')
                if (cleanSlug.matches(Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$"))) {
                    OutlinedButton(
                        onClick = {
                            onSaveRepoSlug(cleanSlug)
                            val targetUrl = (updateState as? UpdateCheckState.UpdateAvailable)?.downloadUrl
                                ?: "https://github.com/$cleanSlug/actions"
                            openUrl(targetUrl)
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_open_downloads_button"),
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(extra.settingsUpdatesOpenDownloads)
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

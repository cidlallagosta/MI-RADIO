package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FmRegionalDirectory
import com.example.data.model.RadioStation
import com.example.data.model.SpanishProvince
import com.example.data.model.SpanishProvincesDirectory
import com.example.localization.LocalExtraStrings
import com.example.viewmodel.RadioUiState

@Composable
internal fun ProvinceDirectoryList(
    state: RadioUiState,
    onProvinceFilterChange: (String) -> Unit,
    onCommunitySelect: (String) -> Unit,
    onSelectProvince: (SpanishProvince) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extra = LocalExtraStrings.current
    val filteredProvinces = remember(state.provinceFilterQuery, state.selectedCommunity) {
        SpanishProvincesDirectory.filter(
            query = state.provinceFilterQuery,
            community = state.selectedCommunity,
        )
    }

    val communities = remember { SpanishProvincesDirectory.communities }

    Column(modifier = modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.provinceFilterQuery,
            onValueChange = onProvinceFilterChange,
            placeholder = { Text(extra.provinceFilterHint) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                )
            },
            trailingIcon = {
                if (state.provinceFilterQuery.isNotEmpty()) {
                    IconButton(onClick = { onProvinceFilterChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = extra.searchClearDesc)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedBorderColor = MaterialTheme.colorScheme.secondary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 6.dp)
                .testTag("province_filter_input"),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 6.dp),
        ) {
            item {
                FilterChip(
                    selected = state.selectedCommunity.isBlank(),
                    onClick = { onCommunitySelect("") },
                    label = { Text("${extra.provinceAllCommunities} (${SpanishProvincesDirectory.allProvinces.size})") },
                )
            }
            items(communities) { community ->
                FilterChip(
                    selected = state.selectedCommunity == community,
                    onClick = { onCommunitySelect(community) },
                    label = {
                        Text(
                            text = community
                                .removePrefix("Comunidad de ")
                                .removePrefix("Comunidad Foral de ")
                                .removePrefix("Principado de ")
                                .removePrefix("Región de "),
                        )
                    },
                )
            }
        }

        if (filteredProvinces.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = "No se encontró ninguna provincia con \"${state.provinceFilterQuery}\"",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(onClick = {
                        onProvinceFilterChange("")
                        onCommunitySelect("")
                    }) {
                        Text("Mostrar todas las provincias")
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("provinces_lazy_list"),
            ) {
                items(filteredProvinces, key = { it.id }) { province ->
                    val nearestZone = FmRegionalDirectory.findNearestZone(
                        province.latitude,
                        province.longitude,
                    )
                    val isActiveZone = nearestZone.id == state.activeZone.id &&
                        SpanishProvincesDirectory.normalize(province.name) ==
                        SpanishProvincesDirectory.normalize(state.activeZone.displayName)

                    ProvinceRowCard(
                        province = province,
                        isActiveZone = isActiveZone,
                        onClick = { onSelectProvince(province) },
                    )
                }
                item { Spacer(modifier = Modifier.height(14.dp)) }
            }
        }
    }
}

@Composable
private fun ProvinceRowCard(
    province: SpanishProvince,
    isActiveZone: Boolean,
    onClick: () -> Unit,
) {
    val initials = remember(province.name) {
        val clean = province.name
            .removePrefix("A ")
            .removePrefix("La ")
            .removePrefix("Las ")
            .removePrefix("Illes ")
            .removePrefix("Santa Cruz de ")
        clean.take(2).uppercase()
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isActiveZone) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isActiveZone) 1.5.dp else 1.dp,
                color = if (isActiveZone) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(16.dp),
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("province_card_${province.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = if (isActiveZone) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (isActiveZone) {
                            MaterialTheme.colorScheme.onSecondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = province.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isActiveZone) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                        ) {
                            Text(
                                text = "Zona actual",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = province.community,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Ver emisoras de ${province.name}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun ProvinceStationsContent(
    province: SpanishProvince,
    state: RadioUiState,
    onBack: () -> Unit,
    onPinProvinceZone: () -> Unit,
    onRetry: () -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onToggleFavorite: (RadioStation) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extra = LocalExtraStrings.current
    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("province_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver a provincias",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = province.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = province.community,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                TextButton(
                    onClick = onPinProvinceZone,
                    modifier = Modifier.testTag("pin_province_zone_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Fijar zona")
                }
            }
        }

        when {
            state.isLoadingProvince -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = extra.provinceLoading,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            state.provinceLocalStations.isEmpty() && state.provinceRegionalStations.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = state.provinceLoadError ?: extra.provinceEmptyStations,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Button(onClick = onRetry) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(extra.provinceRetryButton)
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("province_stations_list"),
                ) {
                    if (state.provinceLocalStations.isNotEmpty()) {
                        item {
                            SectionHeaderRow(
                                title = "Emisoras en ${province.name}",
                                count = state.provinceLocalStations.size,
                            )
                        }
                        items(state.provinceLocalStations, key = { "loc_${it.uuid}" }) { station ->
                            val isCurrent = station.uuid == state.currentStation?.uuid
                            StationRowCard(
                                station = station,
                                isSelected = isCurrent,
                                isPlaying = isCurrent && state.playback.isPlaying,
                                onPlay = { onPlayStation(station) },
                                onToggleFavorite = { onToggleFavorite(station) },
                            )
                        }
                    }

                    if (state.provinceRegionalStations.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            SectionHeaderRow(
                                title = if (state.provinceLocalStations.isEmpty()) {
                                    "Cadenas disponibles en ${province.name}"
                                } else {
                                    "Más emisoras de la comunidad y nacionales"
                                },
                                count = state.provinceRegionalStations.size,
                            )
                        }
                        items(state.provinceRegionalStations, key = { "reg_${it.uuid}" }) { station ->
                            val isCurrent = station.uuid == state.currentStation?.uuid
                            StationRowCard(
                                station = station,
                                isSelected = isCurrent,
                                isPlaying = isCurrent && state.playback.isPlaying,
                                onPlay = { onPlayStation(station) },
                                onToggleFavorite = { onToggleFavorite(station) },
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(14.dp)) }
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    count: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

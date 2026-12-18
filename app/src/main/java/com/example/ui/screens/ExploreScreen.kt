package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RadioStation
import com.example.data.model.SpanishProvince
import com.example.localization.LocalAppStrings
import com.example.ui.components.EqualizerBars
import com.example.ui.components.StationArtwork
import com.example.viewmodel.ExploreMode
import com.example.viewmodel.RadioUiState

private val COUNTRY_OPTIONS = listOf(
    "ES" to "España",
    "MX" to "México",
    "AR" to "Argentina",
    "CO" to "Colombia",
    "ALL" to "Todas",
)

private val GENRE_OPTIONS = listOf(
    "news" to "Noticias",
    "pop" to "Pop",
    "rock" to "Rock",
    "music" to "Éxitos",
    "classical" to "Clásica",
    "sport" to "Deportes",
    "dance" to "Dance",
)

@Composable
fun ExploreScreen(
    state: RadioUiState,
    onSearchQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSubmitSearch: () -> Unit,
    onGenreTagSelect: (String) -> Unit,
    onCountryFilterChange: (String) -> Unit,
    onExploreModeChange: (ExploreMode) -> Unit,
    onProvinceFilterChange: (String) -> Unit,
    onCommunitySelect: (String) -> Unit,
    onSelectProvince: (SpanishProvince) -> Unit,
    onClearProvince: () -> Unit,
    onPinProvinceZone: (SpanishProvince) -> Unit,
    onRetryProvince: () -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onToggleFavorite: (RadioStation) -> Unit,
    onRetryLoad: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    val isSearchingByText = state.searchQuery.isNotBlank()
    val showSearchResults = isSearchingByText || (state.exploreMode == ExploreMode.TOP && state.selectedGenreTag.isNotBlank())

    LaunchedEffect(state.searchFocusToken, state.isSearchExpanded) {
        if (state.isSearchExpanded && state.searchFocusToken > 0) {
            runCatching {
                focusRequester.requestFocus()
                keyboardController?.show()
            }
        }
    }

    BackHandler(enabled = state.isSearchExpanded || state.selectedProvince != null) {
        if (state.isSearchExpanded) {
            keyboardController?.hide()
            onCloseSearch()
        } else if (state.selectedProvince != null) {
            onClearProvince()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        // Header with prominent magnifying glass (lupa) search button
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.exploreTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = strings.exploreSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Prominent Magnifying Glass (Lupa) Button
                FilledIconButton(
                    onClick = {
                        if (state.isSearchExpanded && state.searchQuery.isNotBlank()) {
                            keyboardController?.hide()
                            onSubmitSearch()
                        } else {
                            onToggleSearch()
                        }
                    },
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (state.isSearchExpanded) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        contentColor = if (state.isSearchExpanded) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("explore_search_loupe_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Buscar emisora por nombre",
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            // Expandable Search Input Box triggered by the magnifying glass button
            AnimatedVisibility(
                visible = state.isSearchExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Escribe el nombre de la emisora…") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("clear_search_text_button"),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Borrar texto")
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        keyboardController?.hide()
                                        onCloseSearch()
                                    },
                                    modifier = Modifier.testTag("close_search_bar_button"),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar buscador")
                                }
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboardController?.hide()
                            onSubmitSearch()
                        },
                    ),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("explore_search_input"),
                )
            }

            // Segmented Switcher: Por provincias | Destacadas (hidden only while typing a direct name search)
            if (!isSearchingByText) {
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
                        ExploreModeTab(
                            selected = state.exploreMode == ExploreMode.PROVINCES,
                            label = strings.exploreProvincesTab,
                            icon = Icons.Rounded.LocationOn,
                            onClick = { onExploreModeChange(ExploreMode.PROVINCES) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mode_provinces_tab"),
                        )
                        ExploreModeTab(
                            selected = state.exploreMode == ExploreMode.TOP,
                            label = strings.exploreTopTab,
                            icon = Icons.Rounded.Public,
                            onClick = { onExploreModeChange(ExploreMode.TOP) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mode_top_tab"),
                        )
                    }
                }
            }

            // Country & Genre chips visible in Destacadas mode or direct search
            if (isSearchingByText || state.exploreMode == ExploreMode.TOP) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(COUNTRY_OPTIONS) { (code, label) ->
                        FilterChip(
                            selected = state.settings.countryCodeFilter == code,
                            onClick = { onCountryFilterChange(code) },
                            label = { Text(label) },
                        )
                    }
                }

                if (!isSearchingByText) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(GENRE_OPTIONS) { (tag, label) ->
                            FilterChip(
                                selected = state.selectedGenreTag == tag,
                                onClick = { onGenreTagSelect(tag) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
        }

        // Main Content Area
        when {
            showSearchResults -> {
                StationResultsList(
                    stations = state.searchResults,
                    isLoading = state.isSearching,
                    loadingText = "Buscando \"${state.searchQuery.trim()}\"…",
                    emptyText = "No encontramos ninguna emisora llamada \"${state.searchQuery.trim()}\". Prueba con otra palabra o cambia el filtro de país.",
                    currentStationUuid = state.currentStation?.uuid,
                    isPlaybackPlaying = state.playback.isPlaying,
                    onRetry = onSubmitSearch,
                    onPlayStation = onPlayStation,
                    onToggleFavorite = onToggleFavorite,
                    extraAction = {
                        TextButton(onClick = onCloseSearch) {
                            Text("Cerrar búsqueda")
                        }
                    },
                )
            }

            state.exploreMode == ExploreMode.PROVINCES -> {
                val activeProvince = state.selectedProvince
                if (activeProvince != null) {
                    ProvinceStationsContent(
                        province = activeProvince,
                        state = state,
                        onBack = onClearProvince,
                        onPinProvinceZone = { onPinProvinceZone(activeProvince) },
                        onRetry = onRetryProvince,
                        onPlayStation = onPlayStation,
                        onToggleFavorite = onToggleFavorite,
                    )
                } else {
                    ProvinceDirectoryList(
                        state = state,
                        onProvinceFilterChange = onProvinceFilterChange,
                        onCommunitySelect = onCommunitySelect,
                        onSelectProvince = onSelectProvince,
                    )
                }
            }

            else -> {
                StationResultsList(
                    stations = state.topStations,
                    isLoading = state.isLoadingStations,
                    loadingText = "Cargando emisoras en directo…",
                    emptyText = state.stationLoadError ?: "No hay emisoras disponibles para este filtro.",
                    currentStationUuid = state.currentStation?.uuid,
                    isPlaybackPlaying = state.playback.isPlaying,
                    onRetry = onRetryLoad,
                    onPlayStation = onPlayStation,
                    onToggleFavorite = onToggleFavorite,
                )
            }
        }
    }
}

@Composable
private fun ExploreModeTab(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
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
private fun StationResultsList(
    stations: List<RadioStation>,
    isLoading: Boolean,
    loadingText: String,
    emptyText: String,
    currentStationUuid: String?,
    isPlaybackPlaying: Boolean,
    onRetry: () -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onToggleFavorite: (RadioStation) -> Unit,
    extraAction: (@Composable () -> Unit)? = null,
) {
    when {
        isLoading -> {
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
                        text = loadingText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        stations.isEmpty() -> {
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
                        text = emptyText,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRetry) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reintentar")
                        }
                        extraAction?.invoke()
                    }
                }
            }
        }

        else -> {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(stations, key = { it.uuid }) { station ->
                    val isCurrent = station.uuid == currentStationUuid
                    StationRowCard(
                        station = station,
                        isSelected = isCurrent,
                        isPlaying = isCurrent && isPlaybackPlaying,
                        onPlay = { onPlayStation(station) },
                        onToggleFavorite = { onToggleFavorite(station) },
                    )
                }
                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
internal fun StationRowCard(
    station: RadioStation,
    isSelected: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp),
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StationArtwork(
                faviconUrl = station.faviconUrl,
                stationName = station.name,
                cornerRadius = 12.dp,
                highlightBorder = isPlaying,
                modifier = Modifier.size(48.dp),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = station.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (station.fmFrequencyMhz != null) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ) {
                        Text(
                            text = station.displayFrequencyWithUnit,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (station.fmFrequencyMhz != null) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = "${station.primaryGenre} • ${station.bitrate}k",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (isPlaying) {
                EqualizerBars(isPlaying = true, height = 16.dp, barCount = 3)
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("station_fav_${station.uuid.take(8)}"),
            ) {
                Icon(
                    imageVector = if (station.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (station.isFavorite) "Quitar de favoritas" else "Guardar en favoritas",
                    tint = if (station.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

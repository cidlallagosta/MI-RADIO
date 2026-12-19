package com.example.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RadioStation
import com.example.data.repository.RadioRepository
import com.example.localization.LocalExtraStrings
import com.example.ui.components.EqualizerBars
import com.example.ui.components.StationArtwork
import com.example.viewmodel.RadioUiState

@Composable
fun FavoritesScreen(
    state: RadioUiState,
    onPlayStation: (RadioStation) -> Unit,
    onRemoveFavorite: (String) -> Unit,
    onMoveSlot: (String, Int) -> Unit,
    onOpenExplore: () -> Unit,
    onExportFavoritesJson: () -> String,
    onImportFavoritesJson: (String, (Int) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extra = LocalExtraStrings.current
    val context = LocalContext.current
    var gridMode by remember { mutableStateOf(true) }
    var editingStation by remember { mutableStateOf<RadioStation?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            val json = onExportFavoritesJson()
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) } != null
        }.getOrDefault(false)
        onShowMessage(if (ok) extra.favoritesExportSuccess else extra.favoritesExportError)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val json = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        if (json.isNullOrBlank()) {
            onShowMessage(extra.favoritesImportError)
            return@rememberLauncherForActivityResult
        }
        onImportFavoritesJson(json) { count ->
            when {
                count > 0 -> onShowMessage(String.format(extra.favoritesImportSuccessFormat, count))
                count == 0 -> onShowMessage(extra.favoritesImportEmpty)
                else -> onShowMessage(extra.favoritesImportError)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        // Header with 40-slot memory counter, Export/Import & progress bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = extra.favoritesTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = String.format(extra.favoritesSubtitleFormat, state.favoriteCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { exportLauncher.launch("radio_libre_favoritas.json") },
                        enabled = state.favorites.isNotEmpty(),
                        modifier = Modifier.testTag("favorites_export_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = extra.favoritesExportDesc,
                            tint = if (state.favorites.isNotEmpty()) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            },
                        )
                    }
                    IconButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.testTag("favorites_import_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileUpload,
                            contentDescription = extra.favoritesImportDesc,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    IconButton(
                        onClick = { gridMode = !gridMode },
                        modifier = Modifier.testTag("favorites_toggle_layout"),
                    ) {
                        Icon(
                            imageVector = if (gridMode) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = if (gridMode) "Ver en lista" else "Ver en botones de coche",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { state.favoriteCount.toFloat() / RadioRepository.MAX_FAVORITES.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (state.favoriteCount >= RadioRepository.MAX_FAVORITES) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
        }

        if (state.favorites.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.size(80.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkBorder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                    }
                    Text(
                        text = extra.favoritesEmptyTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = extra.favoritesEmptySubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onOpenExplore,
                        modifier = Modifier.testTag("favorites_empty_explore_button"),
                    ) {
                        Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Explorar emisoras")
                    }
                }
            }
        } else if (gridMode) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(state.favorites, key = { it.uuid }) { station ->
                    val isCurrent = station.uuid == state.currentStation?.uuid
                    FavoritePresetTile(
                        station = station,
                        isPlaying = isCurrent && state.playback.isPlaying,
                        isSelected = isCurrent,
                        onPlay = { onPlayStation(station) },
                        onEditSlot = { editingStation = station },
                        onRemove = { onRemoveFavorite(station.uuid) },
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(state.favorites, key = { it.uuid }) { station ->
                    val isCurrent = station.uuid == state.currentStation?.uuid
                    FavoriteListCard(
                        station = station,
                        isPlaying = isCurrent && state.playback.isPlaying,
                        isSelected = isCurrent,
                        onPlay = { onPlayStation(station) },
                        onEditSlot = { editingStation = station },
                        onRemove = { onRemoveFavorite(station.uuid) },
                    )
                }
            }
        }
    }

    editingStation?.let { station ->
        SlotPickerDialog(
            station = station,
            occupiedSlots = state.favorites.associate { it.presetSlot to it.name },
            onDismiss = { editingStation = null },
            onSelectSlot = { slot ->
                onMoveSlot(station.uuid, slot)
                editingStation = null
            },
        )
    }
}

@Composable
private fun FavoritePresetTile(
    station: RadioStation,
    isPlaying: Boolean,
    isSelected: Boolean,
    onPlay: () -> Unit,
    onEditSlot: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(18.dp),
            )
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onPlay),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = "#${(station.presetSlot ?: 0).toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }

                if (isPlaying) {
                    EqualizerBars(isPlaying = true, height = 14.dp, barCount = 3)
                } else {
                    Text(
                        text = station.displayFrequencyWithUnit,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StationArtwork(
                    faviconUrl = station.faviconUrl,
                    stationName = station.name,
                    cornerRadius = 10.dp,
                    modifier = Modifier.size(36.dp),
                )
                Text(
                    text = station.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                IconButton(onClick = onEditSlot) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Cambiar número de memoria",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Eliminar de favoritas",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoriteListCard(
    station: RadioStation,
    isPlaying: Boolean,
    isSelected: Boolean,
    onPlay: () -> Unit,
    onEditSlot: () -> Unit,
    onRemove: () -> Unit,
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
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = (station.presetSlot ?: 0).toString().padStart(2, '0'),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
            StationArtwork(
                faviconUrl = station.faviconUrl,
                stationName = station.name,
                cornerRadius = 10.dp,
                modifier = Modifier.size(44.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = station.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${station.displayFrequencyWithUnit} • ${station.primaryGenre}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isPlaying) {
                EqualizerBars(isPlaying = true, height = 16.dp, barCount = 3)
            }
            IconButton(onClick = onEditSlot) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Cambiar posición",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Quitar favorita",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun SlotPickerDialog(
    station: RadioStation,
    occupiedSlots: Map<Int?, String>,
    onDismiss: () -> Unit,
    onSelectSlot: (Int) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Mover \"${station.name}\"",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Elige el botón de memoria (01 – 40). Si está ocupado, se intercambiarán.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items((1..RadioRepository.MAX_FAVORITES).toList()) { slot ->
                        val isCurrentSlot = station.presetSlot == slot
                        val isOccupied = occupiedSlots.containsKey(slot)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                isCurrentSlot -> MaterialTheme.colorScheme.primary
                                isOccupied -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectSlot(slot) },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = slot.toString().padStart(2, '0'),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = when {
                                        isCurrentSlot -> MaterialTheme.colorScheme.onPrimary
                                        isOccupied -> MaterialTheme.colorScheme.onSecondaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
    )
}

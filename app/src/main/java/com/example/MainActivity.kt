package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.example.ui.components.HardwareFmInfoSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.navigation.AppDestination
import com.example.ui.screens.CarAndFmScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.TunerScreen
import com.example.ui.theme.OndaLibreTheme
import com.example.viewmodel.RadioViewModel

@OptIn(UnstableApi::class)
class MainActivity : ComponentActivity() {

    private val viewModel: RadioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            OndaLibreTheme(darkTheme = state.settings.darkThemeEnabled) {
                OndaLibreApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun OndaLibreApp(viewModel: RadioViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.TUNER) }
    var showAntennaSheet by rememberSaveable { mutableStateOf(false) }

    // Notification permission launcher on Android 13+ for rich background media controls
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* Playback works regardless; notification shows if granted */ },
    )

    val playStationWithNotifCheck: (com.example.data.model.RadioStation) -> Unit = { station ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        viewModel.playStation(station)
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = currentDestination != AppDestination.TUNER) {
        currentDestination = AppDestination.TUNER
    }

    // Responsive check via BoxWithConstraints (no hardcoded Configuration width/height)
    androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (useRail) 8.dp else 4.dp),
                )
            },
            bottomBar = {
                if (!useRail) {
                    Column(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        AnimatedVisibility(
                            visible = currentDestination != AppDestination.TUNER && state.currentStation != null,
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut(),
                        ) {
                            state.currentStation?.let { station ->
                                MiniPlayerBar(
                                    station = station,
                                    isPlaying = state.playback.isPlaying,
                                    isBuffering = state.playback.isBuffering,
                                    liveIcyTitle = state.playback.liveIcyTitle,
                                    onOpenTuner = { currentDestination = AppDestination.TUNER },
                                    onTogglePlayPause = { viewModel.togglePlayPause() },
                                )
                            }
                        }

                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp,
                        ) {
                            AppDestination.entries.forEach { dest ->
                                val selected = dest == currentDestination
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentDestination = dest },
                                    modifier = Modifier.testTag("nav_${dest.route}"),
                                    icon = {
                                        if (dest == AppDestination.FAVORITES && state.favoriteCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                                    ) {
                                                        Text(state.favoriteCount.toString())
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.label,
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label,
                                            )
                                        }
                                    },
                                    label = { Text(dest.label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = dest == currentDestination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Crossfade(
                        targetState = currentDestination,
                        label = "destination_fade",
                    ) { dest ->
                        when (dest) {
                            AppDestination.TUNER -> TunerScreen(
                                state = state,
                                onTogglePlayPause = { viewModel.togglePlayPause() },
                                onStop = { viewModel.stopPlayback() },
                                onPrevious = { viewModel.playPreviousStation() },
                                onNext = { viewModel.playNextStation() },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onDialChange = { freq, autoTune ->
                                    viewModel.onDialFrequencyChanged(freq, autoTune)
                                },
                                onPlayStation = playStationWithNotifCheck,
                                onRetryLoad = { viewModel.loadTopStations() },
                                onOpenAntennaInfo = {
                                    viewModel.refreshHardwareReport()
                                    showAntennaSheet = true
                                },
                                onOpenCarSettings = { currentDestination = AppDestination.CAR_AND_FM },
                                onOpenExplore = { currentDestination = AppDestination.EXPLORE },
                                onOpenSearch = {
                                    viewModel.openSearch()
                                    currentDestination = AppDestination.EXPLORE
                                },
                                onDismissHandover = { viewModel.dismissHandoverBanner() },
                                onClearError = { viewModel.clearPlaybackError() },
                            )

                            AppDestination.FAVORITES -> FavoritesScreen(
                                state = state,
                                onPlayStation = playStationWithNotifCheck,
                                onRemoveFavorite = { viewModel.removeFavorite(it) },
                                onMoveSlot = { uuid, slot -> viewModel.moveFavoriteSlot(uuid, slot) },
                                onOpenExplore = { currentDestination = AppDestination.EXPLORE },
                            )

                            AppDestination.EXPLORE -> ExploreScreen(
                                state = state,
                                onSearchQueryChange = { viewModel.onSearchQueryChanged(it) },
                                onToggleSearch = { viewModel.toggleSearch() },
                                onCloseSearch = { viewModel.closeSearch() },
                                onSubmitSearch = { viewModel.submitSearchNow() },
                                onGenreTagSelect = { viewModel.onGenreTagSelected(it) },
                                onCountryFilterChange = { viewModel.setCountryFilter(it) },
                                onExploreModeChange = { viewModel.setExploreMode(it) },
                                onProvinceFilterChange = { viewModel.onProvinceFilterChanged(it) },
                                onCommunitySelect = { viewModel.onCommunityFilterSelected(it) },
                                onSelectProvince = { viewModel.selectProvince(it) },
                                onClearProvince = { viewModel.clearSelectedProvince() },
                                onPinProvinceZone = { viewModel.pinProvinceAsZone(it) },
                                onRetryProvince = {
                                    state.selectedProvince?.let { viewModel.loadStationsForProvince(it) }
                                },
                                onPlayStation = playStationWithNotifCheck,
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onRetryLoad = { viewModel.loadTopStations() },
                            )

                            AppDestination.CAR_AND_FM -> CarAndFmScreen(
                                state = state,
                                onSetAutoAfFollow = { viewModel.setAutoAfFollow(it) },
                                onSetCarMode = { viewModel.setCarModeLargeUi(it) },
                                onSetDarkTheme = { viewModel.setDarkTheme(it) },
                                onSetSourceMode = { viewModel.setSourceMode(it) },
                                onSelectManualZone = { viewModel.selectManualZone(it) },
                                onLocationPermissionResult = { viewModel.onLocationPermissionResult(it) },
                                onRefreshHardware = { viewModel.refreshHardwareReport() },
                                onOpenAntennaInfo = {
                                    viewModel.refreshHardwareReport()
                                    showAntennaSheet = true
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAntennaSheet) {
        HardwareFmInfoSheet(
            report = state.hardwareReport,
            onDismiss = { showAntennaSheet = false },
        )
    }
}

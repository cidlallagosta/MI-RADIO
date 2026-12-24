// Sistema Auto-Fix verificado.
package com.example

import android.Manifest
import android.content.pm.ActivityInfo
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import com.example.data.model.ScreenOrientationMode
import com.example.localization.LocalAppStrings
import com.example.localization.LocalExtraStrings
import com.example.localization.resolveAppStrings
import com.example.localization.resolveExtraStrings
import com.example.diagnostics.CrashReportManager
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.CrashRecoveryScreen
import com.example.ui.components.HardwareFmInfoSheet
import com.example.ui.components.ListeningHistorySheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.PendingCrashPromptDialog
import com.example.ui.components.SleepTimerSheet
import com.example.viewmodel.UpdateCheckState
import kotlinx.coroutines.delay
import com.example.ui.navigation.AppDestination
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TunerScreen
import com.example.ui.theme.OndaLibreTheme
import com.example.viewmodel.RadioViewModel

@OptIn(UnstableApi::class)
class MainActivity : ComponentActivity() {

    private val viewModel: RadioViewModel by viewModels()
    private var mainUiActive = false

    override fun onResume() {
        super.onResume()
        if (mainUiActive) {
            viewModel.refreshLocationOnResume()
            viewModel.checkPendingApkInstallOnResume()
        }
    }

    override fun onStop() {
        super.onStop()
        // If the activity stopped cleanly, ensure healthy startup state is recorded to avoid
        // false-positive AbruptProcessExit detections when the user swiftly switches apps
        CrashReportManager.markLaunchHealthy(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Ensure crash capture is active even if a test or system path bypassed Application.onCreate
        CrashReportManager.install(this)
        val needsRecovery = CrashReportManager.checkAndMarkLaunchStarted(this)
        val cachedRepoSlug = CrashReportManager.getCachedRepoSlug(this)
        runCatching { enableEdgeToEdge() }

        setContent {
            var showRecovery by remember { mutableStateOf(needsRecovery) }

            if (showRecovery) {
                SideEffect { mainUiActive = false }
                val recoveryReport = remember { CrashReportManager.getOrCreateRecoveryReport(this@MainActivity) }
                OndaLibreTheme(darkTheme = true) {
                    CrashRecoveryScreen(
                        report = recoveryReport,
                        repoSlug = cachedRepoSlug,
                        onContinueSafeMode = {
                            CrashReportManager.continueInSafeMode(this@MainActivity)
                            showRecovery = false
                        },
                        onRetryNormal = {
                            CrashReportManager.retryNormalLaunch(this@MainActivity)
                            showRecovery = false
                        },
                    )
                }
            } else {
                SideEffect { mainUiActive = true }
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                LaunchedEffect(Unit) {
                    // Mark startup healthy once initial UI has composed and rendered
                    delay(800L)
                    CrashReportManager.markLaunchHealthy(this@MainActivity)
                }
                LaunchedEffect(state.settings.updateRepoSlug) {
                    if (state.settings.updateRepoSlug.isNotBlank()) {
                        CrashReportManager.setCachedRepoSlug(this@MainActivity, state.settings.updateRepoSlug)
                    }
                }
                LaunchedEffect(state.settings.screenOrientation) {
                    if (CrashReportManager.isSafeModeActive()) return@LaunchedEffect
                    val desiredOrientation = when (state.settings.screenOrientation) {
                        ScreenOrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        ScreenOrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        ScreenOrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                    if (requestedOrientation != desiredOrientation) {
                        runCatching { requestedOrientation = desiredOrientation }
                    }
                }
                OndaLibreTheme(darkTheme = state.settings.darkThemeEnabled) {
                    OndaLibreApp(viewModel = viewModel)
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun OndaLibreApp(viewModel: RadioViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingCrash by CrashReportManager.pendingCrash.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val appStrings = remember(state.settings.appLanguage) {
        resolveAppStrings(state.settings.appLanguage)
    }
    val extraStrings = remember(state.settings.appLanguage) {
        resolveExtraStrings(state.settings.appLanguage)
    }

    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.TUNER) }
    var showAntennaSheet by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showEqualizer by rememberSaveable { mutableStateOf(false) }
    var showSleepTimer by rememberSaveable { mutableStateOf(false) }
    var showHistory by rememberSaveable { mutableStateOf(false) }

    // Notification permission launcher on Android 13+ for rich background media controls
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* Playback works regardless; notification shows if granted */ },
    )

    // One-shot fine+coarse GPS permission launcher so real phones lock onto their province on first launch
    val startupLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { results ->
            val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            viewModel.onLocationPermissionResult(granted)
        },
    )

    LaunchedEffect(Unit) {
        if (CrashReportManager.isSafeModeActive()) return@LaunchedEffect
        val prefs = context.getSharedPreferences("mi_radio_location_meta", android.content.Context.MODE_PRIVATE)
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            // Ensure tracking starts right away even if DataStore arrived late
            viewModel.refreshLocationOnResume()
        } else if (!prefs.getBoolean("auto_prompted_v2", false)) {
            delay(500L)
            val latestSettings = viewModel.uiState.value.settings
            if (latestSettings.autoAfFollowEnabled && latestSettings.manualZoneId == null) {
                prefs.edit().putBoolean("auto_prompted_v2", true).apply()
                startupLocationLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            }
        }
    }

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

    BackHandler(enabled = !showSettings && !showEqualizer && currentDestination != AppDestination.TUNER) {
        currentDestination = AppDestination.TUNER
    }

    CompositionLocalProvider(
        LocalAppStrings provides appStrings,
        LocalExtraStrings provides extraStrings,
    ) {
    // Responsive check via BoxWithConstraints (no hardcoded Configuration width/height)
    androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val isFullCarDeck = currentDestination == AppDestination.TUNER &&
            state.settings.carModeLargeUi &&
            !showSettings &&
            !showEqualizer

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
                if (!useRail && !showSettings && !showEqualizer && !isFullCarDeck) {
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
                                    isReconnecting = state.playback.isReconnecting,
                                    reconnectAttempt = state.playback.reconnectAttempt,
                                    maxReconnectAttempts = state.playback.maxReconnectAttempts,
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
                                val localizedLabel = when (dest) {
                                    AppDestination.TUNER -> appStrings.navTuner
                                    AppDestination.FAVORITES -> appStrings.navFavorites
                                    AppDestination.EXPLORE -> appStrings.navExplore
                                }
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
                                                    contentDescription = localizedLabel,
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = localizedLabel,
                                            )
                                        }
                                    },
                                    label = { Text(localizedLabel, maxLines = 1) },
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
                if (useRail && !showSettings && !showEqualizer && !isFullCarDeck) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = dest == currentDestination
                            val localizedLabel = when (dest) {
                                AppDestination.TUNER -> appStrings.navTuner
                                AppDestination.FAVORITES -> appStrings.navFavorites
                                AppDestination.EXPLORE -> appStrings.navExplore
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = localizedLabel,
                                    )
                                },
                                label = { Text(localizedLabel) },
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
                                onExactFrequencySubmit = { freq ->
                                    viewModel.tuneToExactFrequency(freq, showNotFoundToast = true)
                                },
                                onSaveCurrentToSlot = { slot ->
                                    viewModel.saveCurrentToSlot(slot)
                                },
                                onOpenCarMode = {
                                    viewModel.setCarModeLargeUi(true)
                                },
                                onExitCarMode = {
                                    viewModel.setCarModeLargeUi(false)
                                },
                                onPlayStation = playStationWithNotifCheck,
                                onRetryLoad = { viewModel.loadTopStations() },
                                onOpenAntennaInfo = {
                                    viewModel.refreshHardwareReport()
                                    showAntennaSheet = true
                                },
                                onOpenCarSettings = { showSettings = true },
                                onOpenExplore = { currentDestination = AppDestination.EXPLORE },
                                onOpenSearch = {
                                    viewModel.openSearch()
                                    currentDestination = AppDestination.EXPLORE
                                },
                                onOpenSettings = { showSettings = true },
                                onSetScreenOrientation = { mode ->
                                    viewModel.setScreenOrientation(mode)
                                    val label = when (mode) {
                                        ScreenOrientationMode.AUTO -> extraStrings.orientationAuto
                                        ScreenOrientationMode.PORTRAIT -> extraStrings.orientationPortrait
                                        ScreenOrientationMode.LANDSCAPE -> extraStrings.orientationLandscape
                                    }
                                    viewModel.emitMessage(String.format(extraStrings.orientationToastFormat, label))
                                },
                                onOpenEqualizer = { showEqualizer = true },
                                onOpenSleepTimer = { showSleepTimer = true },
                                onOpenHistory = { showHistory = true },
                                onDismissHandover = { viewModel.dismissHandoverBanner() },
                                onClearError = { viewModel.clearPlaybackError() },
                            )

                            AppDestination.FAVORITES -> FavoritesScreen(
                                state = state,
                                onPlayStation = playStationWithNotifCheck,
                                onRemoveFavorite = { viewModel.removeFavorite(it) },
                                onMoveSlot = { uuid, slot -> viewModel.moveFavoriteSlot(uuid, slot) },
                                onOpenExplore = { currentDestination = AppDestination.EXPLORE },
                                onExportFavoritesJson = { viewModel.exportFavoritesJson() },
                                onImportFavoritesJson = { json, cb -> viewModel.importFavoritesJson(json, cb) },
                                onShowMessage = { viewModel.emitMessage(it) },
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
                        }
                    }

                    // Overlay SettingsScreen (unified gear: audio, language, orientation, 52 provinces, GPS/AF, updates)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showSettings && !showEqualizer,
                        enter = fadeIn() + slideInVertically { it / 8 },
                        exit = fadeOut() + slideOutVertically { it / 8 },
                    ) {
                        SettingsScreen(
                            state = state,
                            onBack = { showSettings = false },
                            onSelectLanguage = { viewModel.setAppLanguage(it) },
                            onSetChannelMode = { viewModel.setAudioChannelMode(it) },
                            onSetScreenOrientation = { viewModel.setScreenOrientation(it) },
                            onOpenEqualizer = { showEqualizer = true },
                            onSetCarMode = { viewModel.setCarModeLargeUi(it) },
                            onSetDarkTheme = { viewModel.setDarkTheme(it) },
                            onSetAutoResume = { viewModel.setAutoResumeEnabled(it) },
                            onSetAutoAfFollow = { viewModel.setAutoAfFollow(it) },
                            onSelectManualZone = { viewModel.selectManualZone(it) },
                            onPinProvince = { viewModel.pinProvinceAsZone(it) },
                            onLocationPermissionResult = { viewModel.onLocationPermissionResult(it) },
                            onSyncGpsNow = { viewModel.syncGpsNow() },
                            onSetSourceMode = { viewModel.setSourceMode(it) },
                            onRefreshHardware = { viewModel.refreshHardwareReport() },
                            onOpenAntennaInfo = {
                                viewModel.refreshHardwareReport()
                                showAntennaSheet = true
                            },
                            onToggleAutoCheckUpdates = { viewModel.setAutoCheckUpdates(it) },
                            onSaveUpdateRepoSlug = { viewModel.setUpdateRepoSlug(it) },
                            onCheckUpdatesNow = { viewModel.checkForAppUpdates(it) },
                            onUpdateNow = { viewModel.openUpdateDialog() },
                            onShowMessage = { viewModel.emitMessage(it) },
                        )
                    }

                    // Overlay EqualizerScreen (audio studio)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showEqualizer,
                        enter = fadeIn() + slideInVertically { it / 8 },
                        exit = fadeOut() + slideOutVertically { it / 8 },
                    ) {
                        EqualizerScreen(
                            config = state.activeAudioFx,
                            savedProfiles = state.settings.savedEqProfiles,
                            capabilities = state.audioCapabilities,
                            currentStation = state.currentStation,
                            stationHasOverride = state.activeStationHasOverride,
                            onBack = { showEqualizer = false },
                            onUpdateConfig = { viewModel.updateAudioFx(it) },
                            onSaveProfile = { viewModel.saveCustomEqProfile(it) },
                            onApplyProfile = { viewModel.applyCustomEqProfile(it) },
                            onDeleteProfile = { viewModel.deleteCustomEqProfile(it) },
                            onSaveStationOverride = {
                                viewModel.saveOverrideForCurrentStation(extraStrings.stationMemorySavedMsg)
                            },
                            onClearStationOverride = {
                                viewModel.clearOverrideForCurrentStation(extraStrings.stationMemoryClearedMsg)
                            },
                            onShowMessage = { viewModel.emitMessage(it) },
                        )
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

    if (showSleepTimer) {
        SleepTimerSheet(
            remainingSeconds = state.sleepTimerRemainingSec,
            onSelectMinutes = { mins ->
                viewModel.setSleepTimer(mins, extraStrings.sleepTimerExpiredMessage)
            },
            onDismiss = { showSleepTimer = false },
        )
    }

    if (showHistory) {
        ListeningHistorySheet(
            recentStations = state.settings.recentStations,
            recentSongs = state.settings.recentSongs,
            activeZone = state.activeZone,
            onPlayStation = playStationWithNotifCheck,
            onClearHistory = { viewModel.clearHistory() },
            onDismiss = { showHistory = false },
        )
    }

    pendingCrash?.let { report ->
        PendingCrashPromptDialog(
            report = report,
            repoSlug = state.settings.updateRepoSlug,
            onCopy = {
                CrashReportManager.copyToClipboard(context, report)
                viewModel.emitMessage("Informe copiado. Ya puedes pegarlo aquí.")
                CrashReportManager.dismissPendingCrash(context)
            },
            onShare = {
                CrashReportManager.shareReport(context, report)
                CrashReportManager.dismissPendingCrash(context)
            },
            onOpenGitHub = {
                val opened = CrashReportManager.openGitHubIssue(context, state.settings.updateRepoSlug, report)
                if (!opened) {
                    viewModel.emitMessage("Configura usuario/repositorio en Ajustes → Actualizaciones.")
                }
                CrashReportManager.dismissPendingCrash(context)
            },
            onDismiss = {
                CrashReportManager.dismissPendingCrash(context)
            },
        )
    }

    val availableUpdate = state.updateCheckState as? UpdateCheckState.UpdateAvailable
    if (state.showUpdateDialog && availableUpdate != null) {
        AppUpdateDialog(
            info = availableUpdate.info,
            downloadState = state.updateDownloadState,
            onUpdateNow = { viewModel.startApkUpdateDownload() },
            onRetryInstall = { viewModel.retryInstallDownloadedApk() },
            onDismiss = { viewModel.dismissUpdateDialog() },
        )
    }
    }
}

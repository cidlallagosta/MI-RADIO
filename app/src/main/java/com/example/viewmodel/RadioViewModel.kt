package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.example.audio.AudioEngineBridge
import com.example.audio.PlaybackUiState
import com.example.audio.RadioPlayerController
import com.example.data.local.RadioDatabase
import com.example.data.local.RadioPreferences
import com.example.data.local.RadioUserSettings
import com.example.data.model.AfHandoverEvent
import com.example.data.model.AppLanguage
import com.example.data.model.AudioChannelMode
import com.example.data.model.AudioFxConfig
import com.example.data.model.AudioHardwareCapabilities
import com.example.data.model.FmHardwareDetector
import com.example.data.model.FmHardwareReport
import com.example.data.model.FmRegionalDirectory
import com.example.data.model.FmZone
import com.example.data.model.PlaybackSourceMode
import com.example.data.model.RadioStation
import com.example.data.model.RecentSongEntry
import com.example.data.model.RecentStationEntry
import com.example.data.model.SavedEqProfile
import com.example.data.model.ScreenOrientationMode
import com.example.data.model.SpanishProvince
import com.example.data.model.StationAudioOverride
import com.example.data.repository.FavoriteResult
import com.example.data.repository.RadioRepository
import com.example.data.remote.AppMoshi
import com.example.localization.applySystemAppLocale
import com.example.location.ZoneTracker
import com.example.location.ZoneTrackingState
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class ExploreMode {
    PROVINCES,
    TOP,
}

sealed class UpdateCheckState {
    data object Idle : UpdateCheckState()
    data object Checking : UpdateCheckState()
    data object MissingRepo : UpdateCheckState()
    data object UpToDate : UpdateCheckState()
    data class UpdateAvailable(val info: com.example.update.ReleaseUpdateInfo) : UpdateCheckState() {
        val latestTag: String get() = info.latestTag
        val downloadUrl: String get() = info.htmlUrl
    }
    data object Error : UpdateCheckState()
}

data class RadioUiState(
    val settings: RadioUserSettings = RadioUserSettings(),
    val activeZone: FmZone = FmRegionalDirectory.defaultZone,
    val zoneTracking: ZoneTrackingState = ZoneTrackingState(),
    val hardwareReport: FmHardwareReport? = null,
    val topStations: List<RadioStation> = emptyList(),
    val searchResults: List<RadioStation> = emptyList(),
    val favorites: List<RadioStation> = emptyList(),
    val currentStation: RadioStation? = null,
    val playback: PlaybackUiState = PlaybackUiState(),
    val isLoadingStations: Boolean = true,
    val isSearching: Boolean = false,
    val stationLoadError: String? = null,
    val searchQuery: String = "",
    val selectedGenreTag: String = "",
    val isSearchExpanded: Boolean = false,
    val searchFocusToken: Int = 0,
    val exploreMode: ExploreMode = ExploreMode.PROVINCES,
    val selectedProvince: SpanishProvince? = null,
    val selectedCommunity: String = "",
    val provinceFilterQuery: String = "",
    val provinceLocalStations: List<RadioStation> = emptyList(),
    val provinceRegionalStations: List<RadioStation> = emptyList(),
    val isLoadingProvince: Boolean = false,
    val provinceLoadError: String? = null,
    val audioCapabilities: AudioHardwareCapabilities = AudioHardwareCapabilities(),
    val activeAudioFx: AudioFxConfig = AudioFxConfig(),
    val sleepTimerRemainingSec: Int? = null,
    val dialFrequencyMhz: Float = 93.9f,
    val lastHandoverEvent: AfHandoverEvent? = null,
    val updateCheckState: UpdateCheckState = UpdateCheckState.Idle,
    val updateDownloadState: com.example.update.UpdateDownloadState = com.example.update.UpdateDownloadState.Idle,
    val showUpdateDialog: Boolean = false,
) {
    val favoriteCount: Int get() = favorites.size
    val isCurrentFavorite: Boolean
        get() = currentStation?.let { cur -> favorites.any { it.uuid == cur.uuid } } ?: false
    val currentFavoriteSlot: Int?
        get() = currentStation?.let { cur -> favorites.firstOrNull { it.uuid == cur.uuid }?.presetSlot }
    val activeStationHasOverride: Boolean
        get() = currentStation?.uuid?.let { it in settings.stationAudioOverrides } ?: false
}

@UnstableApi
class RadioViewModel(application: Application) : AndroidViewModel(application) {

    private val database = RadioDatabase.getInstance(application)
    private val repository = RadioRepository(database.favoriteStationDao())
    private val preferences = RadioPreferences(application)
    private val playerController = RadioPlayerController(application)
    private val zoneTracker = ZoneTracker(application)

    private val _uiState = MutableStateFlow(RadioUiState())
    val uiState: StateFlow<RadioUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var searchJob: Job? = null
    private var provinceJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var dialTuneJob: Job? = null
    private var lastAutoZoneId: String? = null
    private var autoResumeAttempted: Boolean = false
    private var settingsLoadedOnce: Boolean = false
    private var lastLoadedCountry: String? = null
    private var lastRecordedIcyTitle: String? = null

    private val stationCacheFile by lazy {
        File(getApplication<Application>().filesDir, "top_stations_cache.json")
    }
    private val stationCacheAdapter by lazy {
        val listType = Types.newParameterizedType(List::class.java, com.example.data.repository.FavoriteBackupItem::class.java)
        AppMoshi.instance.adapter<List<com.example.data.repository.FavoriteBackupItem>>(listType)
    }

    init {
        observeSettingsAndFavorites()
        observePlayback()
        observeZoneTracking()
        observeAudioCapabilities()
        // Show cached stations immediately, then refresh live streams & connect audio service off critical path
        viewModelScope.launch {
            restoreCachedStationsFast()
            loadTopStations()
        }
        if (!com.example.diagnostics.CrashReportManager.isSafeModeActive()) {
            viewModelScope.launch(Dispatchers.Default) {
                delay(250)
                withContext(Dispatchers.Main) {
                    playerController.connect()
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            refreshHardwareReport()
        }
    }

    private fun observeAudioCapabilities() {
        viewModelScope.launch {
            AudioEngineBridge.capabilities.collect { caps ->
                _uiState.update { it.copy(audioCapabilities = caps) }
            }
        }
    }

    private fun observeSettingsAndFavorites() {
        viewModelScope.launch {
            preferences.settingsFlow.collect { settings ->
                val manualZone = settings.manualZoneId?.let { id ->
                    FmRegionalDirectory.zones.firstOrNull { it.id == id }
                }
                val newActiveZone = manualZone
                    ?: _uiState.value.zoneTracking.detectedZone
                    ?: FmRegionalDirectory.defaultZone

                val currentStation = _uiState.value.currentStation
                val seedCurrent = if (currentStation == null && !settings.lastStationUuid.isNullOrBlank() && !settings.lastStationStreamUrl.isNullOrBlank()) {
                    RadioStation(
                        uuid = settings.lastStationUuid,
                        name = settings.lastStationName.orEmpty().ifBlank { "Mi RADIO" },
                        streamUrl = settings.lastStationStreamUrl,
                        countryCode = settings.countryCodeFilter,
                        fmFrequencyMhz = settings.lastStationFreqMhz?.toFloatOrNull(),
                    ).let { FmRegionalDirectory.enrichForZone(it, newActiveZone) }
                } else {
                    currentStation
                }
                val effectiveFx = resolveEffectiveAudioFx(seedCurrent?.uuid, settings)
                AudioEngineBridge.updateConfig(effectiveFx)
                _uiState.update { state ->
                    state.copy(
                        settings = settings,
                        activeZone = newActiveZone,
                        currentStation = seedCurrent,
                        dialFrequencyMhz = seedCurrent?.fmFrequencyMhz ?: state.dialFrequencyMhz,
                        activeAudioFx = effectiveFx,
                    )
                }

                if (!settingsLoadedOnce) {
                    settingsLoadedOnce = true
                    lastLoadedCountry = settings.countryCodeFilter
                    if (!com.example.diagnostics.CrashReportManager.isSafeModeActive()) {
                        tryAutoResume(settings)
                        if (settings.autoAfFollowEnabled && zoneTracker.checkPermission()) {
                            zoneTracker.startTracking(forceImmediateSync = true)
                        }
                        if (settings.autoCheckUpdatesEnabled) {
                            checkForAppUpdates(settings.updateRepoSlug, silentIfMissing = true, openDialogOnFound = true)
                        }
                    }
                } else if (lastLoadedCountry != settings.countryCodeFilter) {
                    lastLoadedCountry = settings.countryCodeFilter
                    loadTopStations(countryCode = settings.countryCodeFilter)
                }
            }
        }

        viewModelScope.launch {
            combine(
                repository.observeFavoriteEntities(),
                _uiState.mapActiveZone(),
            ) { entities, zone ->
                entities.map { it.toDomain(zone) }
            }.collect { favorites ->
                val favUuids = favorites.associate { it.uuid to it.presetSlot }
                _uiState.update { state ->
                    val updatedTop = state.topStations.map {
                        it.copy(
                            isFavorite = it.uuid in favUuids,
                            presetSlot = favUuids[it.uuid],
                        )
                    }
                    val updatedSearch = state.searchResults.map {
                        it.copy(
                            isFavorite = it.uuid in favUuids,
                            presetSlot = favUuids[it.uuid],
                        )
                    }
                    val updatedProvinceLocal = state.provinceLocalStations.map {
                        it.copy(
                            isFavorite = it.uuid in favUuids,
                            presetSlot = favUuids[it.uuid],
                        )
                    }
                    val updatedProvinceRegional = state.provinceRegionalStations.map {
                        it.copy(
                            isFavorite = it.uuid in favUuids,
                            presetSlot = favUuids[it.uuid],
                        )
                    }
                    val updatedCurrent = state.currentStation?.let { cur ->
                        cur.copy(
                            isFavorite = cur.uuid in favUuids,
                            presetSlot = favUuids[cur.uuid],
                        )
                    }
                    state.copy(
                        favorites = favorites,
                        topStations = updatedTop,
                        searchResults = updatedSearch,
                        provinceLocalStations = updatedProvinceLocal,
                        provinceRegionalStations = updatedProvinceRegional,
                        currentStation = updatedCurrent,
                    )
                }
            }
        }
    }

    private fun StateFlow<RadioUiState>.mapActiveZone() =
        kotlinx.coroutines.flow.flow {
            var last: FmZone? = null
            collect { state ->
                if (state.activeZone != last) {
                    last = state.activeZone
                    emit(state.activeZone)
                }
            }
        }.distinctUntilChanged()

    private fun observePlayback() {
        viewModelScope.launch {
            playerController.state.collect { playback ->
                _uiState.update { it.copy(playback = playback) }
                val rawTitle = playback.liveIcyTitle?.trim().orEmpty()
                val station = _uiState.value.currentStation
                if (rawTitle.length >= 3 && station != null && rawTitle != lastRecordedIcyTitle) {
                    lastRecordedIcyTitle = rawTitle
                    val existing = _uiState.value.settings.recentSongs
                    if (existing.firstOrNull()?.title != rawTitle ||
                        existing.firstOrNull()?.stationUuid != station.uuid
                    ) {
                        val updated = (listOf(
                            RecentSongEntry(
                                title = rawTitle,
                                stationName = station.name,
                                stationUuid = station.uuid,
                            )
                        ) + existing).take(30)
                        _uiState.update { it.copy(settings = it.settings.copy(recentSongs = updated)) }
                        preferences.setRecentSongs(updated)
                    }
                }
            }
        }
    }

    private fun observeZoneTracking() {
        viewModelScope.launch {
            zoneTracker.state.collect { tracking ->
                val prevZone = _uiState.value.activeZone
                val manualId = _uiState.value.settings.manualZoneId
                val nextZone = if (manualId != null) {
                    FmRegionalDirectory.zones.firstOrNull { it.id == manualId } ?: prevZone
                } else {
                    tracking.detectedZone ?: prevZone
                }

                _uiState.update { it.copy(zoneTracking = tracking, activeZone = nextZone) }

                if (
                    manualId == null &&
                    tracking.detectedZone != null &&
                    tracking.detectedZone.id != lastAutoZoneId
                ) {
                    val isInitial = lastAutoZoneId == null
                    lastAutoZoneId = tracking.detectedZone.id
                    if (!isInitial && _uiState.value.settings.autoAfFollowEnabled) {
                        handleZoneHandover(prevZone, tracking.detectedZone)
                    } else {
                        reEnrichStationsForZone(tracking.detectedZone)
                        if (isInitial && tracking.detectedZone.id != prevZone.id) {
                            loadTopStations()
                        }
                    }
                }
            }
        }
    }

    fun refreshHardwareReport() {
        viewModelScope.launch(Dispatchers.IO) {
            val report = FmHardwareDetector.inspect(getApplication())
            _uiState.update { it.copy(hardwareReport = report) }
        }
    }

    private suspend fun restoreCachedStationsFast() {
        val zone = _uiState.value.activeZone
        val cached = withContext(Dispatchers.IO) {
            runCatching {
                if (!stationCacheFile.exists()) return@runCatching emptyList()
                val text = stationCacheFile.readText()
                stationCacheAdapter.fromJson(text).orEmpty().map { item ->
                    RadioStation(
                        uuid = item.uuid,
                        name = item.name,
                        streamUrl = item.streamUrl,
                        faviconUrl = item.faviconUrl,
                        country = item.country,
                        countryCode = item.countryCode,
                        state = item.state,
                        tags = item.tags,
                        codec = item.codec,
                        bitrate = item.bitrate,
                        votes = item.votes,
                        homepage = item.homepage,
                        fmFrequencyMhz = item.fmFrequencyMhz,
                        chainId = item.chainId,
                    ).let { FmRegionalDirectory.enrichForZone(it, zone) }
                }
            }.getOrDefault(emptyList())
        }
        if (cached.isNotEmpty() && _uiState.value.topStations.isEmpty()) {
            val favMap = _uiState.value.favorites.associate { it.uuid to it.presetSlot }
            val withFavs = cached.map { it.copy(isFavorite = it.uuid in favMap, presetSlot = favMap[it.uuid]) }
            _uiState.update { state ->
                val cur = state.currentStation ?: withFavs.firstOrNull()
                state.copy(
                    topStations = withFavs,
                    currentStation = cur,
                    dialFrequencyMhz = cur?.fmFrequencyMhz ?: state.dialFrequencyMhz,
                    isLoadingStations = false,
                )
            }
        }
    }

    private fun saveCachedStationsAsync(stations: List<RadioStation>) {
        val snapshot = stations.take(50)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val items = snapshot.mapIndexed { idx, s ->
                    com.example.data.repository.FavoriteBackupItem(
                        uuid = s.uuid,
                        presetSlot = s.presetSlot ?: (idx + 1),
                        name = s.name,
                        streamUrl = s.streamUrl,
                        faviconUrl = s.faviconUrl,
                        country = s.country,
                        countryCode = s.countryCode,
                        state = s.state,
                        tags = s.tags,
                        codec = s.codec,
                        bitrate = s.bitrate,
                        votes = s.votes,
                        homepage = s.homepage,
                        fmFrequencyMhz = s.fmFrequencyMhz,
                        chainId = s.chainId,
                    )
                }
                stationCacheFile.writeText(stationCacheAdapter.toJson(items))
            }
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        zoneTracker.refreshPermissionState()
        if (granted) {
            // Clear any manual override so the real GPS location takes priority immediately
            viewModelScope.launch {
                preferences.setManualZoneId(null)
                zoneTracker.startTracking(forceImmediateSync = true)
            }
            _messages.tryEmit("Sincronizando ubicación real por GPS…")
        } else {
            _messages.tryEmit("Permiso denegado. Puedes elegir tu provincia manualmente en Ajustes.")
        }
    }

    fun syncGpsNow() {
        zoneTracker.refreshPermissionState()
        if (!zoneTracker.checkPermission()) {
            _messages.tryEmit("Activa el permiso de ubicación para sincronizar tu provincia.")
            return
        }
        if (!zoneTracker.checkSystemLocationEnabled()) {
            _messages.tryEmit("Activa la Ubicación del móvil en los ajustes del sistema.")
            return
        }
        viewModelScope.launch {
            preferences.setManualZoneId(null)
            zoneTracker.startTracking(forceImmediateSync = true)
            val detected = zoneTracker.state.value.detectedProvince
            if (detected != null) {
                _messages.tryEmit("GPS sincronizado: ${detected.name}")
            } else {
                _messages.tryEmit("Buscando señal GPS real…")
            }
        }
    }

    fun refreshLocationOnResume() {
        if (com.example.diagnostics.CrashReportManager.isSafeModeActive()) return
        val prevHasPerm = _uiState.value.zoneTracking.hasLocationPermission
        zoneTracker.refreshPermissionState()
        val nowHasPerm = zoneTracker.checkPermission()
        if (nowHasPerm && _uiState.value.settings.autoAfFollowEnabled) {
            val shouldForce = !prevHasPerm || _uiState.value.zoneTracking.detectedProvince == null
            if (shouldForce || !_uiState.value.zoneTracking.isTrackingActive) {
                zoneTracker.startTracking(forceImmediateSync = shouldForce)
            }
        }
    }

    fun startLocationTrackingIfPermitted() {
        if (zoneTracker.checkPermission()) {
            zoneTracker.startTracking()
        }
    }

    fun selectManualZone(zone: FmZone?) {
        val prevZone = _uiState.value.activeZone
        viewModelScope.launch {
            preferences.setManualZoneId(zone?.id)
            val targetZone = zone ?: _uiState.value.zoneTracking.detectedZone
                ?: FmRegionalDirectory.defaultZone
            _uiState.update { it.copy(activeZone = targetZone) }
            if (zone == null && zoneTracker.checkPermission()) {
                zoneTracker.startTracking(forceImmediateSync = true)
            }
            if (targetZone.id != prevZone.id) {
                handleZoneHandover(prevZone, targetZone)
            } else {
                reEnrichStationsForZone(targetZone)
            }
        }
    }

    private fun handleZoneHandover(fromZone: FmZone, toZone: FmZone) {
        reEnrichStationsForZone(toZone)
        val current = _uiState.value.currentStation ?: return
        val newFreq = FmRegionalDirectory.frequencyForChain(current.chainId, toZone)
        val updatedCurrent = current.copy(fmFrequencyMhz = newFreq ?: current.fmFrequencyMhz)
        val province = _uiState.value.zoneTracking.detectedProvince

        _uiState.update { state ->
            state.copy(
                currentStation = updatedCurrent,
                dialFrequencyMhz = updatedCurrent.fmFrequencyMhz ?: state.dialFrequencyMhz,
                lastHandoverEvent = AfHandoverEvent(
                    stationName = updatedCurrent.name,
                    fromZone = fromZone.displayName,
                    toZone = toZone.displayName,
                    newFrequencyMhz = newFreq,
                ),
            )
        }
        playerController.updateStationMetadata(updatedCurrent)

        if (newFreq != null) {
            val formatted = String.format(java.util.Locale.US, "%.1f MHz", newFreq)
            _messages.tryEmit("AF ${toZone.displayName}: ${updatedCurrent.name} → $formatted")
        }

        // Proactively resolve the local regional stream for the new zone whenever it's a chain
        val currentScore = FmRegionalDirectory.localPriorityScore(updatedCurrent, toZone, province)
        if (_uiState.value.playback.errorMessage != null || (updatedCurrent.chainId != null && currentScore <= 0)) {
            viewModelScope.launch {
                val match = repository.findStrongestRegionalMatch(updatedCurrent, toZone, province)
                if (match != null && match.uuid != updatedCurrent.uuid) {
                    playStation(match)
                }
            }
        }
    }

    private fun reEnrichStationsForZone(zone: FmZone) {
        val province = _uiState.value.zoneTracking.detectedProvince
        _uiState.update { state ->
            val enrichedTop = state.topStations
                .map { FmRegionalDirectory.enrichForZone(it, zone) }
                .sortedWith(
                    compareByDescending<RadioStation> {
                        val s = FmRegionalDirectory.localPriorityScore(it, zone, province)
                        when {
                            s >= 900 -> 3
                            s >= 300 -> 2
                            s >= 0 -> 1
                            else -> 0
                        }
                    }.thenByDescending { it.fmFrequencyMhz != null }
                        .thenByDescending { it.votes }
                )
            state.copy(
                topStations = enrichedTop,
                searchResults = state.searchResults.map { FmRegionalDirectory.enrichForZone(it, zone) },
                currentStation = state.currentStation?.let { FmRegionalDirectory.enrichForZone(it, zone) },
            )
        }
    }

    fun loadTopStations(countryCode: String = _uiState.value.settings.countryCodeFilter) {
        viewModelScope.launch {
            val showLoading = _uiState.value.topStations.isEmpty()
            _uiState.update { it.copy(isLoadingStations = showLoading, stationLoadError = null) }
            runCatching {
                val favMap = _uiState.value.favorites.associate { it.uuid to it.presetSlot }
                val activeZone = _uiState.value.activeZone
                val province = _uiState.value.zoneTracking.detectedProvince
                val fetched = repository.fetchTopStations(
                    countryCode = countryCode,
                    zone = activeZone,
                    province = province,
                    limit = 90,
                ).map { station ->
                    station.copy(
                        isFavorite = station.uuid in favMap,
                        presetSlot = favMap[station.uuid],
                    )
                }
                if (fetched.isNotEmpty() && countryCode == "ES") {
                    saveCachedStationsAsync(fetched)
                }
                val selected = _uiState.value.currentStation ?: run {
                    val lastUuid = _uiState.value.settings.lastStationUuid
                    fetched.firstOrNull { it.uuid == lastUuid }
                        ?: _uiState.value.favorites.firstOrNull()
                        ?: fetched.firstOrNull()
                }
                val effectiveFx = resolveEffectiveAudioFx(selected?.uuid, _uiState.value.settings)
                AudioEngineBridge.updateConfig(effectiveFx)
                _uiState.update { state ->
                    state.copy(
                        topStations = fetched,
                        currentStation = selected,
                        activeAudioFx = effectiveFx,
                        dialFrequencyMhz = selected?.fmFrequencyMhz ?: state.dialFrequencyMhz,
                        isLoadingStations = false,
                        stationLoadError = if (fetched.isEmpty()) "No se encontraron emisoras para esta región." else null,
                    )
                }
                if (!autoResumeAttempted && settingsLoadedOnce) {
                    tryAutoResume(_uiState.value.settings)
                }
            }.onFailure {
                _uiState.update { state ->
                    state.copy(
                        isLoadingStations = false,
                        stationLoadError = if (state.topStations.isEmpty()) {
                            "No se pudo conectar al directorio de emisoras. Revisa tu conexión y pulsa Reintentar."
                        } else null,
                    )
                }
            }
        }
    }

    fun openSearch() {
        _uiState.update {
            it.copy(
                isSearchExpanded = true,
                searchFocusToken = it.searchFocusToken + 1,
            )
        }
    }

    fun closeSearch() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                isSearchExpanded = false,
                searchQuery = "",
                searchResults = emptyList(),
                isSearching = false,
            )
        }
    }

    fun toggleSearch() {
        if (_uiState.value.isSearchExpanded) {
            if (_uiState.value.searchQuery.isNotBlank()) {
                submitSearchNow()
            } else {
                closeSearch()
            }
        } else {
            openSearch()
        }
    }

    fun submitSearchNow() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            executeSearch(_uiState.value.searchQuery, _uiState.value.selectedGenreTag)
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query, isSearchExpanded = true) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(360)
            executeSearch(query, _uiState.value.selectedGenreTag)
        }
    }

    fun onGenreTagSelected(tag: String) {
        val next = if (_uiState.value.selectedGenreTag == tag) "" else tag
        _uiState.update { it.copy(selectedGenreTag = next) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            executeSearch(_uiState.value.searchQuery, next)
        }
    }

    fun setExploreMode(mode: ExploreMode) {
        _uiState.update { it.copy(exploreMode = mode) }
    }

    fun onProvinceFilterChanged(query: String) {
        _uiState.update { it.copy(provinceFilterQuery = query) }
    }

    fun onCommunityFilterSelected(community: String) {
        val next = if (_uiState.value.selectedCommunity == community) "" else community
        _uiState.update { it.copy(selectedCommunity = next) }
    }

    fun selectProvince(province: SpanishProvince) {
        _uiState.update {
            it.copy(
                selectedProvince = province,
                exploreMode = ExploreMode.PROVINCES,
                isSearchExpanded = false,
                searchQuery = "",
                searchResults = emptyList(),
            )
        }
        loadStationsForProvince(province)
    }

    fun clearSelectedProvince() {
        provinceJob?.cancel()
        _uiState.update {
            it.copy(
                selectedProvince = null,
                provinceLocalStations = emptyList(),
                provinceRegionalStations = emptyList(),
                isLoadingProvince = false,
                provinceLoadError = null,
            )
        }
    }

    fun loadStationsForProvince(province: SpanishProvince) {
        provinceJob?.cancel()
        provinceJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingProvince = true,
                    provinceLoadError = null,
                    provinceLocalStations = emptyList(),
                    provinceRegionalStations = emptyList(),
                )
            }
            val zone = FmRegionalDirectory.findNearestZone(province.latitude, province.longitude)
            runCatching {
                val result = repository.fetchStationsByProvince(province, zone)
                val favMap = _uiState.value.favorites.associate { it.uuid to it.presetSlot }
                val localFav = result.localStations.map {
                    it.copy(isFavorite = it.uuid in favMap, presetSlot = favMap[it.uuid])
                }
                val regionalFav = result.regionalStations.map {
                    it.copy(isFavorite = it.uuid in favMap, presetSlot = favMap[it.uuid])
                }
                _uiState.update {
                    it.copy(
                        provinceLocalStations = localFav,
                        provinceRegionalStations = regionalFav,
                        isLoadingProvince = false,
                        provinceLoadError = if (localFav.isEmpty() && regionalFav.isEmpty()) {
                            "No se encontraron emisoras disponibles para ${province.name}."
                        } else null,
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        isLoadingProvince = false,
                        provinceLoadError = "No se pudieron cargar las emisoras de ${province.name}. Comprueba tu conexión y pulsa Reintentar.",
                    )
                }
            }
        }
    }

    fun pinProvinceAsZone(province: SpanishProvince) {
        val zone = FmRegionalDirectory.findNearestZone(province.latitude, province.longitude)
        selectManualZone(zone)
        _messages.tryEmit("Zona FM ajustada a ${zone.displayName} (${province.name})")
    }

    private suspend fun executeSearch(query: String, tag: String) {
        if (query.isBlank() && tag.isBlank()) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        _uiState.update { it.copy(isSearching = true) }
        val countryFilter = _uiState.value.settings.countryCodeFilter.takeIf { it.isNotBlank() && it != "ALL" }
        runCatching {
            val favMap = _uiState.value.favorites.associate { it.uuid to it.presetSlot }
            val results = repository.searchStations(
                query = query.trim(),
                countryCode = countryFilter,
                tag = tag,
                zone = _uiState.value.activeZone,
                province = _uiState.value.zoneTracking.detectedProvince,
                limit = 60,
            ).map { station ->
                station.copy(
                    isFavorite = station.uuid in favMap,
                    presetSlot = favMap[station.uuid],
                )
            }
            _uiState.update { it.copy(searchResults = results, isSearching = false) }
        }.onFailure {
            _uiState.update { it.copy(isSearching = false) }
            _messages.tryEmit("Error al buscar emisoras. Inténtalo de nuevo.")
        }
    }

    fun playStation(station: RadioStation) {
        val enriched = FmRegionalDirectory.enrichForZone(station, _uiState.value.activeZone)
        val favSlot = _uiState.value.favorites.firstOrNull { it.uuid == enriched.uuid }?.presetSlot
        val finalStation = enriched.copy(isFavorite = favSlot != null, presetSlot = favSlot)
        val effectiveFx = resolveEffectiveAudioFx(finalStation.uuid, _uiState.value.settings)
        AudioEngineBridge.updateConfig(effectiveFx)

        val updatedRecentStations = (
            listOf(RecentStationEntry.fromDomain(finalStation)) +
                _uiState.value.settings.recentStations.filterNot { it.uuid == finalStation.uuid }
            ).take(20)

        _uiState.update {
            it.copy(
                currentStation = finalStation,
                activeAudioFx = effectiveFx,
                dialFrequencyMhz = finalStation.fmFrequencyMhz ?: it.dialFrequencyMhz,
                settings = it.settings.copy(recentStations = updatedRecentStations),
            )
        }
        playerController.playStation(finalStation)
        viewModelScope.launch {
            preferences.saveLastStation(
                uuid = finalStation.uuid,
                name = finalStation.name,
                streamUrl = finalStation.streamUrl,
                freqMhz = finalStation.fmFrequencyMhz,
            )
            preferences.setRecentStations(updatedRecentStations)
        }
    }

    fun togglePlayPause() {
        playerController.togglePlayPause(_uiState.value.currentStation)
    }

    fun stopPlayback() {
        playerController.stop()
    }

    fun playNextStation() {
        val pool = getTuningPool()
        if (pool.isEmpty()) return
        val currentIdx = pool.indexOfFirst { it.uuid == _uiState.value.currentStation?.uuid }
        val nextIdx = if (currentIdx < 0) 0 else (currentIdx + 1) % pool.size
        playStation(pool[nextIdx])
    }

    fun playPreviousStation() {
        val pool = getTuningPool()
        if (pool.isEmpty()) return
        val currentIdx = pool.indexOfFirst { it.uuid == _uiState.value.currentStation?.uuid }
        val prevIdx = if (currentIdx <= 0) pool.lastIndex else currentIdx - 1
        playStation(pool[prevIdx])
    }

    fun onDialFrequencyChanged(freqMhz: Float, autoTune: Boolean) {
        val clamped = freqMhz.coerceIn(87.5f, 108.0f)
        val snapped = kotlin.math.round(clamped * 10f) / 10f
        _uiState.update { it.copy(dialFrequencyMhz = snapped) }
        if (autoTune) {
            dialTuneJob?.cancel()
            dialTuneJob = viewModelScope.launch {
                delay(180)
                tuneToExactFrequency(snapped, showNotFoundToast = false)
            }
        }
    }

    /**
     * Tunes immediately to an exact FM frequency typed by the user or stepped with -/+.
     * Always prioritizes the local/provincial emission for the active zone over Madrid.
     */
    fun tuneToExactFrequency(freqMhz: Float, showNotFoundToast: Boolean = true) {
        val clamped = freqMhz.coerceIn(87.5f, 108.0f)
        val snapped = kotlin.math.round(clamped * 10f) / 10f
        _uiState.update { it.copy(dialFrequencyMhz = snapped) }

        val zone = _uiState.value.activeZone
        val province = _uiState.value.zoneTracking.detectedProvince
        val candidates = (
            _uiState.value.provinceLocalStations +
                _uiState.value.provinceRegionalStations +
                getTuningPool() +
                _uiState.value.topStations
            ).distinctBy { it.uuid }

        dialTuneJob?.cancel()
        dialTuneJob = viewModelScope.launch {
            val match = repository.resolveStationForFrequency(
                freqMhz = snapped,
                zone = zone,
                province = province,
                candidatePool = candidates,
            )
            if (match != null) {
                if (match.uuid != _uiState.value.currentStation?.uuid || showNotFoundToast) {
                    playStation(match.copy(fmFrequencyMhz = snapped))
                    if (showNotFoundToast) {
                        _messages.tryEmit(
                            "${String.format(java.util.Locale.US, "%.1f", snapped)} MHz → ${match.name}"
                        )
                    }
                }
            } else if (showNotFoundToast) {
                _messages.tryEmit(
                    "Sin emisora en ${String.format(java.util.Locale.US, "%.1f", snapped)} MHz (${province?.name ?: zone.displayName})"
                )
            }
        }
    }

    fun toggleFavorite(station: RadioStation) {
        viewModelScope.launch {
            when (val result = repository.toggleFavorite(station)) {
                is FavoriteResult.Added -> _messages.tryEmit(
                    "Guardada en Memoria #${result.slot.toString().padStart(2, '0')} (${station.name})"
                )
                FavoriteResult.Removed -> _messages.tryEmit("Eliminada de favoritas")
                FavoriteResult.LimitReached -> _messages.tryEmit(
                    "Límite de 40 favoritas alcanzado. Elimina una para guardar otra."
                )
            }
        }
    }

    fun saveCurrentToSlot(slot: Int) {
        val current = _uiState.value.currentStation ?: return
        viewModelScope.launch {
            when (repository.saveToSpecificSlot(current, slot)) {
                is FavoriteResult.Added -> _messages.tryEmit(
                    "${current.name} asignada a Memoria #${slot.toString().padStart(2, '0')}"
                )
                else -> _messages.tryEmit("No se pudo guardar en ese espacio.")
            }
        }
    }

    fun removeFavorite(uuid: String) {
        viewModelScope.launch {
            repository.removeFavorite(uuid)
            _messages.tryEmit("Emisora eliminada de favoritas")
        }
    }

    fun moveFavoriteSlot(uuid: String, targetSlot: Int) {
        viewModelScope.launch {
            repository.moveFavoriteToSlot(uuid, targetSlot)
        }
    }

    fun setAutoAfFollow(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAutoAfFollow(enabled)
            if (enabled) startLocationTrackingIfPermitted()
            else zoneTracker.stopTracking()
        }
    }

    fun setCarModeLargeUi(enabled: Boolean) {
        viewModelScope.launch { preferences.setCarModeLargeUi(enabled) }
    }

    fun setAutoResumeEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoResumeEnabled(enabled) }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoCheckUpdates(enabled) }
    }

    fun setUpdateRepoSlug(slug: String) {
        val cleaned = slug.trim().removePrefix("https://github.com/").trim('/')
        viewModelScope.launch { preferences.setUpdateRepoSlug(cleaned) }
    }

    fun checkForAppUpdates(
        rawSlug: String = _uiState.value.settings.updateRepoSlug,
        silentIfMissing: Boolean = false,
        openDialogOnFound: Boolean = true,
    ) {
        val app = getApplication<Application>()
        val slug = com.example.update.AppUpdateManager.resolveRepoSlug(app, rawSlug)
        if (slug == null) {
            if (!silentIfMissing) {
                _uiState.update { it.copy(updateCheckState = UpdateCheckState.MissingRepo) }
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(updateCheckState = UpdateCheckState.Checking) }
            val outcome = withContext(Dispatchers.IO) {
                com.example.update.AppUpdateManager.checkLatestRelease(slug)
            }
            when (outcome) {
                com.example.update.ReleaseCheckOutcome.MissingRepo -> {
                    _uiState.update {
                        it.copy(
                            updateCheckState = if (silentIfMissing) UpdateCheckState.Idle else UpdateCheckState.MissingRepo,
                        )
                    }
                }
                com.example.update.ReleaseCheckOutcome.UpToDate -> {
                    _uiState.update { it.copy(updateCheckState = UpdateCheckState.UpToDate) }
                }
                is com.example.update.ReleaseCheckOutcome.Available -> {
                    _uiState.update {
                        it.copy(
                            updateCheckState = UpdateCheckState.UpdateAvailable(outcome.info),
                            updateDownloadState = com.example.update.UpdateDownloadState.Idle,
                            showUpdateDialog = openDialogOnFound || it.showUpdateDialog,
                        )
                    }
                }
                com.example.update.ReleaseCheckOutcome.Error -> {
                    _uiState.update {
                        it.copy(
                            updateCheckState = if (silentIfMissing) UpdateCheckState.Idle else UpdateCheckState.Error,
                        )
                    }
                }
            }
        }
    }

    fun openUpdateDialog() {
        if (_uiState.value.updateCheckState is UpdateCheckState.UpdateAvailable) {
            _uiState.update { it.copy(showUpdateDialog = true) }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(showUpdateDialog = false) }
    }

    fun startApkUpdateDownload() {
        val available = _uiState.value.updateCheckState as? UpdateCheckState.UpdateAvailable ?: return
        val app = getApplication<Application>()
        viewModelScope.launch {
            _uiState.update {
                it.copy(updateDownloadState = com.example.update.UpdateDownloadState.Downloading(null))
            }
            val result = withContext(Dispatchers.IO) {
                com.example.update.AppUpdateManager.downloadApk(
                    context = app,
                    info = available.info,
                    onProgress = { pct ->
                        _uiState.update {
                            it.copy(updateDownloadState = com.example.update.UpdateDownloadState.Downloading(pct))
                        }
                    },
                )
            }
            result.onSuccess { file ->
                if (com.example.update.AppUpdateManager.canInstallPackages(app)) {
                    _uiState.update {
                        it.copy(updateDownloadState = com.example.update.UpdateDownloadState.ReadyToInstall(file))
                    }
                    val launched = com.example.update.AppUpdateManager.launchApkInstaller(app, file)
                    if (!launched) {
                        _uiState.update {
                            it.copy(
                                updateDownloadState = com.example.update.UpdateDownloadState.Error(
                                    "No se pudo abrir el instalador de Android."
                                ),
                            )
                        }
                    }
                } else {
                    _uiState.update {
                        it.copy(updateDownloadState = com.example.update.UpdateDownloadState.PermissionNeeded(file))
                    }
                    com.example.update.AppUpdateManager.openUnknownSourcesSettings(app)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        updateDownloadState = com.example.update.UpdateDownloadState.Error(
                            err.message ?: "No se pudo descargar el archivo APK."
                        ),
                    )
                }
            }
        }
    }

    fun retryInstallDownloadedApk() {
        val app = getApplication<Application>()
        val file = when (val s = _uiState.value.updateDownloadState) {
            is com.example.update.UpdateDownloadState.ReadyToInstall -> s.apkFile
            is com.example.update.UpdateDownloadState.PermissionNeeded -> s.apkFile
            else -> return
        }
        if (com.example.update.AppUpdateManager.canInstallPackages(app)) {
            _uiState.update {
                it.copy(updateDownloadState = com.example.update.UpdateDownloadState.ReadyToInstall(file))
            }
            com.example.update.AppUpdateManager.launchApkInstaller(app, file)
        } else {
            com.example.update.AppUpdateManager.openUnknownSourcesSettings(app)
        }
    }

    fun checkPendingApkInstallOnResume() {
        val app = getApplication<Application>()
        val s = _uiState.value.updateDownloadState
        if (s is com.example.update.UpdateDownloadState.PermissionNeeded &&
            com.example.update.AppUpdateManager.canInstallPackages(app)
        ) {
            retryInstallDownloadedApk()
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { preferences.setDarkTheme(enabled) }
    }

    fun setAppLanguage(language: AppLanguage) {
        applySystemAppLocale(getApplication(), language)
        _uiState.update { it.copy(settings = it.settings.copy(appLanguage = language)) }
        viewModelScope.launch { preferences.setAppLanguage(language) }
    }

    fun setScreenOrientation(mode: ScreenOrientationMode) {
        _uiState.update { it.copy(settings = it.settings.copy(screenOrientation = mode)) }
        viewModelScope.launch { preferences.setScreenOrientation(mode) }
    }

    fun setAudioChannelMode(mode: AudioChannelMode) {
        val nextFx = _uiState.value.activeAudioFx.copy(channelMode = mode.name)
        updateAudioFx(nextFx)
    }

    fun updateAudioFx(config: AudioFxConfig) {
        AudioEngineBridge.updateConfig(config)
        val current = _uiState.value.currentStation
        val hasOverride = current != null && current.uuid in _uiState.value.settings.stationAudioOverrides
        if (hasOverride && current != null) {
            val updatedOverride = config.toStationOverride(current.uuid, current.name)
            val nextOverrides = _uiState.value.settings.stationAudioOverrides + (current.uuid to updatedOverride)
            _uiState.update {
                it.copy(
                    activeAudioFx = config,
                    settings = it.settings.copy(stationAudioOverrides = nextOverrides),
                )
            }
            viewModelScope.launch { preferences.setStationAudioOverrides(nextOverrides) }
        } else {
            _uiState.update {
                it.copy(
                    activeAudioFx = config,
                    settings = it.settings.copy(audioFx = config),
                )
            }
            viewModelScope.launch { preferences.setAudioFx(config) }
        }
    }

    fun saveOverrideForCurrentStation(successMessage: String) {
        val current = _uiState.value.currentStation ?: return
        val override = _uiState.value.activeAudioFx.toStationOverride(current.uuid, current.name)
        val nextOverrides = _uiState.value.settings.stationAudioOverrides + (current.uuid to override)
        _uiState.update { it.copy(settings = it.settings.copy(stationAudioOverrides = nextOverrides)) }
        viewModelScope.launch { preferences.setStationAudioOverrides(nextOverrides) }
        _messages.tryEmit(successMessage)
    }

    fun clearOverrideForCurrentStation(clearedMessage: String) {
        val current = _uiState.value.currentStation ?: return
        if (current.uuid !in _uiState.value.settings.stationAudioOverrides) return
        val nextOverrides = _uiState.value.settings.stationAudioOverrides - current.uuid
        val globalFx = _uiState.value.settings.audioFx
        AudioEngineBridge.updateConfig(globalFx)
        _uiState.update {
            it.copy(
                activeAudioFx = globalFx,
                settings = it.settings.copy(stationAudioOverrides = nextOverrides),
            )
        }
        viewModelScope.launch { preferences.setStationAudioOverrides(nextOverrides) }
        _messages.tryEmit(clearedMessage)
    }

    fun setSleepTimer(minutes: Int?, expiredMessage: String) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _uiState.update { it.copy(sleepTimerRemainingSec = null) }
            return
        }
        val totalSeconds = minutes * 60
        _uiState.update { it.copy(sleepTimerRemainingSec = totalSeconds) }
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _uiState.update { it.copy(sleepTimerRemainingSec = remaining.takeIf { r -> r > 0 }) }
            }
            stopPlayback()
            _messages.tryEmit(expiredMessage)
        }
    }

    fun clearHistory() {
        lastRecordedIcyTitle = null
        _uiState.update {
            it.copy(
                settings = it.settings.copy(
                    recentStations = emptyList(),
                    recentSongs = emptyList(),
                )
            )
        }
        viewModelScope.launch {
            preferences.setRecentStations(emptyList())
            preferences.setRecentSongs(emptyList())
        }
    }

    fun exportFavoritesJson(): String {
        return repository.exportFavoritesToJson(_uiState.value.favorites)
    }

    fun importFavoritesJson(json: String, onResult: (Int) -> Unit) {
        viewModelScope.launch {
            val count = repository.importFavoritesFromJson(json)
            onResult(count)
        }
    }

    fun saveCustomEqProfile(name: String) {
        val fx = _uiState.value.settings.audioFx
        val profile = SavedEqProfile(
            id = java.util.UUID.randomUUID().toString(),
            name = name,
            bandMode = fx.bandMode,
            gains10 = fx.gains10,
            parametricBands = fx.parametricBands,
            bassBoostPercent = fx.bassBoostPercent,
            virtualizerPercent = fx.virtualizerPercent,
            preampDb = fx.preampDb,
            limiterEnabled = fx.limiterEnabled,
            autoEqProfileId = fx.autoEqProfileId,
            importedAutoEqName = fx.importedAutoEqName,
            importedAutoEqGains10 = fx.importedAutoEqGains10,
        )
        val updatedList = _uiState.value.settings.savedEqProfiles + profile
        _uiState.update { it.copy(settings = it.settings.copy(savedEqProfiles = updatedList)) }
        viewModelScope.launch { preferences.setSavedEqProfiles(updatedList) }
        _messages.tryEmit("✓ $name")
    }

    fun applyCustomEqProfile(profile: SavedEqProfile) {
        val nextFx = _uiState.value.settings.audioFx.copy(
            eqEnabled = true,
            bandMode = profile.bandMode,
            activePresetId = com.example.data.model.EqPreset.CUSTOM.id,
            gains10 = profile.gains10,
            parametricBands = profile.parametricBands,
            bassBoostPercent = profile.bassBoostPercent,
            virtualizerPercent = profile.virtualizerPercent,
            preampDb = profile.preampDb,
            limiterEnabled = profile.limiterEnabled,
            autoEqProfileId = profile.autoEqProfileId,
            importedAutoEqName = profile.importedAutoEqName,
            importedAutoEqGains10 = profile.importedAutoEqGains10,
        )
        updateAudioFx(nextFx)
        _messages.tryEmit(profile.name)
    }

    fun deleteCustomEqProfile(profileId: String) {
        val updatedList = _uiState.value.settings.savedEqProfiles.filterNot { it.id == profileId }
        _uiState.update { it.copy(settings = it.settings.copy(savedEqProfiles = updatedList)) }
        viewModelScope.launch { preferences.setSavedEqProfiles(updatedList) }
    }

    fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }

    fun setSourceMode(mode: PlaybackSourceMode) {
        viewModelScope.launch {
            preferences.setSourceMode(mode)
            refreshHardwareReport()
        }
    }

    fun setCountryFilter(countryCode: String) {
        viewModelScope.launch {
            preferences.setCountryCode(countryCode)
            loadTopStations(countryCode)
        }
    }

    fun dismissHandoverBanner() {
        _uiState.update { it.copy(lastHandoverEvent = null) }
    }

    fun clearPlaybackError() {
        playerController.clearError()
    }

    private fun getTuningPool(): List<RadioStation> {
        val favs = _uiState.value.favorites
        return if (favs.size >= 2) favs else _uiState.value.topStations
    }

    private fun resolveEffectiveAudioFx(stationUuid: String?, settings: RadioUserSettings): AudioFxConfig {
        val override = stationUuid?.let { settings.stationAudioOverrides[it] } ?: return settings.audioFx
        return AudioFxConfig(
            eqEnabled = override.eqEnabled,
            channelMode = override.channelMode,
            bandMode = override.bandMode,
            activePresetId = override.activePresetId,
            gains10 = override.gains10,
            parametricBands = override.parametricBands,
            bassBoostPercent = override.bassBoostPercent,
            virtualizerPercent = override.virtualizerPercent,
            preampDb = override.preampDb,
            limiterEnabled = override.limiterEnabled,
            autoEqProfileId = override.autoEqProfileId,
            importedAutoEqName = override.importedAutoEqName,
            importedAutoEqGains10 = override.importedAutoEqGains10,
        )
    }

    private fun AudioFxConfig.toStationOverride(uuid: String, name: String): StationAudioOverride {
        return StationAudioOverride(
            stationUuid = uuid,
            stationName = name,
            channelMode = channelMode,
            eqEnabled = eqEnabled,
            bandMode = bandMode,
            activePresetId = activePresetId,
            gains10 = gains10,
            parametricBands = parametricBands,
            bassBoostPercent = bassBoostPercent,
            virtualizerPercent = virtualizerPercent,
            preampDb = preampDb,
            limiterEnabled = limiterEnabled,
            autoEqProfileId = autoEqProfileId,
            importedAutoEqName = importedAutoEqName,
            importedAutoEqGains10 = importedAutoEqGains10,
        )
    }

    private fun tryAutoResume(settings: RadioUserSettings) {
        if (autoResumeAttempted || !settings.autoResumeEnabled) return
        val lastUuid = settings.lastStationUuid
        val lastUrl = settings.lastStationStreamUrl
        val lastName = settings.lastStationName
        if (lastUuid.isNullOrBlank() && lastUrl.isNullOrBlank()) return

        val fromKnown = _uiState.value.favorites.firstOrNull { it.uuid == lastUuid }
            ?: _uiState.value.topStations.firstOrNull { it.uuid == lastUuid }
            ?: settings.recentStations.firstOrNull { it.uuid == lastUuid }?.toDomain(_uiState.value.activeZone)
        val fallback = if (!lastUuid.isNullOrBlank() && !lastUrl.isNullOrBlank() && !lastName.isNullOrBlank()) {
            RadioStation(
                uuid = lastUuid,
                name = lastName,
                streamUrl = lastUrl,
                faviconUrl = "",
                country = "",
                countryCode = settings.countryCodeFilter,
                state = "",
                tags = "",
                codec = "",
                bitrate = 0,
                votes = 0,
                homepage = "",
                fmFrequencyMhz = settings.lastStationFreqMhz?.toFloatOrNull(),
                chainId = null,
            )
        } else {
            null
        }
        val target = fromKnown ?: fallback ?: return
        autoResumeAttempted = true
        playStation(target)
    }

    override fun onCleared() {
        sleepTimerJob?.cancel()
        zoneTracker.stopTracking()
        playerController.release()
        super.onCleared()
    }
}

package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.AudioFxConfig
import com.example.data.model.PlaybackSourceMode
import com.example.data.model.RecentSongEntry
import com.example.data.model.RecentStationEntry
import com.example.data.model.SavedEqProfile
import com.example.data.model.ScreenOrientationMode
import com.example.data.model.StationAudioOverride
import com.example.data.remote.AppMoshi
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.radioDataStore: DataStore<Preferences> by preferencesDataStore(name = "onda_libre_prefs")

data class RadioUserSettings(
    val autoAfFollowEnabled: Boolean = true,
    val autoResumeEnabled: Boolean = false,
    val carModeLargeUi: Boolean = false,
    val darkThemeEnabled: Boolean = true,
    val sourceMode: PlaybackSourceMode = PlaybackSourceMode.AUTO_NO_HEADPHONES,
    val countryCodeFilter: String = "ES",
    val manualZoneId: String? = null,
    val lastStationUuid: String? = null,
    val lastStationName: String? = null,
    val lastStationStreamUrl: String? = null,
    val lastStationFreqMhz: String? = null,
    val appLanguage: AppLanguage = AppLanguage.SPANISH,
    val screenOrientation: ScreenOrientationMode = ScreenOrientationMode.AUTO,
    val audioFx: AudioFxConfig = AudioFxConfig(),
    val savedEqProfiles: List<SavedEqProfile> = emptyList(),
    val stationAudioOverrides: Map<String, StationAudioOverride> = emptyMap(),
    val recentSongs: List<RecentSongEntry> = emptyList(),
    val recentStations: List<RecentStationEntry> = emptyList(),
    val autoCheckUpdatesEnabled: Boolean = false,
    val updateRepoSlug: String = "",
)

class RadioPreferences(private val context: Context) {

    private val moshi get() = AppMoshi.instance

    private val audioFxAdapter by lazy { moshi.adapter(AudioFxConfig::class.java) }
    private val savedProfilesAdapter by lazy {
        val listType = Types.newParameterizedType(List::class.java, SavedEqProfile::class.java)
        moshi.adapter<List<SavedEqProfile>>(listType)
    }
    private val overridesAdapter by lazy {
        val mapType = Types.newParameterizedType(
            Map::class.java,
            String::class.java,
            StationAudioOverride::class.java,
        )
        moshi.adapter<Map<String, StationAudioOverride>>(mapType)
    }
    private val recentSongsAdapter by lazy {
        val listType = Types.newParameterizedType(List::class.java, RecentSongEntry::class.java)
        moshi.adapter<List<RecentSongEntry>>(listType)
    }
    private val recentStationsAdapter by lazy {
        val listType = Types.newParameterizedType(List::class.java, RecentStationEntry::class.java)
        moshi.adapter<List<RecentStationEntry>>(listType)
    }

    private object Keys {
        val AUTO_AF_FOLLOW = booleanPreferencesKey("auto_af_follow")
        val AUTO_RESUME = booleanPreferencesKey("auto_resume_last_station")
        val CAR_MODE_LARGE = booleanPreferencesKey("car_mode_large")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val SOURCE_MODE = stringPreferencesKey("source_mode")
        val COUNTRY_CODE = stringPreferencesKey("country_code")
        val MANUAL_ZONE_ID = stringPreferencesKey("manual_zone_id")
        val LAST_UUID = stringPreferencesKey("last_station_uuid")
        val LAST_NAME = stringPreferencesKey("last_station_name")
        val LAST_URL = stringPreferencesKey("last_station_url")
        val LAST_FREQ = stringPreferencesKey("last_station_freq")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val SCREEN_ORIENTATION = stringPreferencesKey("screen_orientation_mode")
        val AUDIO_FX_JSON = stringPreferencesKey("audio_fx_json")
        val SAVED_EQ_PROFILES_JSON = stringPreferencesKey("saved_eq_profiles_json")
        val STATION_AUDIO_OVERRIDES_JSON = stringPreferencesKey("station_audio_overrides_json")
        val RECENT_SONGS_JSON = stringPreferencesKey("recent_songs_json")
        val RECENT_STATIONS_JSON = stringPreferencesKey("recent_stations_json")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val UPDATE_REPO_SLUG = stringPreferencesKey("update_repo_slug")
    }

    val settingsFlow: Flow<RadioUserSettings> = context.radioDataStore.data.map { prefs ->
        val modeName = prefs[Keys.SOURCE_MODE]
        val mode = PlaybackSourceMode.entries.firstOrNull { it.name == modeName }
            ?: PlaybackSourceMode.AUTO_NO_HEADPHONES

        val langTag = prefs[Keys.APP_LANGUAGE]
        val appLanguage = if (langTag == null) AppLanguage.SPANISH else AppLanguage.fromTag(langTag)
        val screenOrientation = ScreenOrientationMode.fromName(prefs[Keys.SCREEN_ORIENTATION])

        val audioFx = prefs[Keys.AUDIO_FX_JSON]?.let { json ->
            runCatching { audioFxAdapter.fromJson(json) }.getOrNull()
        } ?: AudioFxConfig()

        val savedProfiles = prefs[Keys.SAVED_EQ_PROFILES_JSON]?.let { json ->
            runCatching { savedProfilesAdapter.fromJson(json) }.getOrNull()
        } ?: emptyList()

        val overrides = prefs[Keys.STATION_AUDIO_OVERRIDES_JSON]?.let { json ->
            runCatching { overridesAdapter.fromJson(json) }.getOrNull()
        } ?: emptyMap()

        val recentSongs = prefs[Keys.RECENT_SONGS_JSON]?.let { json ->
            runCatching { recentSongsAdapter.fromJson(json) }.getOrNull()
        } ?: emptyList()

        val recentStations = prefs[Keys.RECENT_STATIONS_JSON]?.let { json ->
            runCatching { recentStationsAdapter.fromJson(json) }.getOrNull()
        } ?: emptyList()

        RadioUserSettings(
            autoAfFollowEnabled = prefs[Keys.AUTO_AF_FOLLOW] ?: true,
            autoResumeEnabled = prefs[Keys.AUTO_RESUME] ?: false,
            carModeLargeUi = prefs[Keys.CAR_MODE_LARGE] ?: false,
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: true,
            sourceMode = mode,
            countryCodeFilter = prefs[Keys.COUNTRY_CODE] ?: "ES",
            manualZoneId = prefs[Keys.MANUAL_ZONE_ID],
            lastStationUuid = prefs[Keys.LAST_UUID],
            lastStationName = prefs[Keys.LAST_NAME],
            lastStationStreamUrl = prefs[Keys.LAST_URL],
            lastStationFreqMhz = prefs[Keys.LAST_FREQ],
            appLanguage = appLanguage,
            screenOrientation = screenOrientation,
            audioFx = audioFx,
            savedEqProfiles = savedProfiles,
            stationAudioOverrides = overrides,
            recentSongs = recentSongs,
            recentStations = recentStations,
            autoCheckUpdatesEnabled = prefs[Keys.AUTO_CHECK_UPDATES] ?: false,
            updateRepoSlug = prefs[Keys.UPDATE_REPO_SLUG].orEmpty(),
        )
    }

    suspend fun setAutoAfFollow(enabled: Boolean) {
        context.radioDataStore.edit { it[Keys.AUTO_AF_FOLLOW] = enabled }
    }

    suspend fun setAutoResumeEnabled(enabled: Boolean) {
        context.radioDataStore.edit { it[Keys.AUTO_RESUME] = enabled }
    }

    suspend fun setCarModeLargeUi(enabled: Boolean) {
        context.radioDataStore.edit { it[Keys.CAR_MODE_LARGE] = enabled }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.radioDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setSourceMode(mode: PlaybackSourceMode) {
        context.radioDataStore.edit { it[Keys.SOURCE_MODE] = mode.name }
    }

    suspend fun setCountryCode(code: String) {
        context.radioDataStore.edit { it[Keys.COUNTRY_CODE] = code }
    }

    suspend fun setManualZoneId(zoneId: String?) {
        context.radioDataStore.edit { prefs ->
            if (zoneId == null) prefs.remove(Keys.MANUAL_ZONE_ID)
            else prefs[Keys.MANUAL_ZONE_ID] = zoneId
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.radioDataStore.edit { it[Keys.APP_LANGUAGE] = language.tag }
    }

    suspend fun setScreenOrientation(mode: ScreenOrientationMode) {
        context.radioDataStore.edit { it[Keys.SCREEN_ORIENTATION] = mode.name }
    }

    suspend fun setAudioFx(config: AudioFxConfig) {
        val json = runCatching { audioFxAdapter.toJson(config) }.getOrNull() ?: return
        context.radioDataStore.edit { it[Keys.AUDIO_FX_JSON] = json }
    }

    suspend fun setSavedEqProfiles(profiles: List<SavedEqProfile>) {
        val json = runCatching { savedProfilesAdapter.toJson(profiles) }.getOrNull() ?: return
        context.radioDataStore.edit { it[Keys.SAVED_EQ_PROFILES_JSON] = json }
    }

    suspend fun setStationAudioOverrides(overrides: Map<String, StationAudioOverride>) {
        val json = runCatching { overridesAdapter.toJson(overrides) }.getOrNull() ?: return
        context.radioDataStore.edit { it[Keys.STATION_AUDIO_OVERRIDES_JSON] = json }
    }

    suspend fun setRecentSongs(songs: List<RecentSongEntry>) {
        val json = runCatching { recentSongsAdapter.toJson(songs) }.getOrNull() ?: return
        context.radioDataStore.edit { it[Keys.RECENT_SONGS_JSON] = json }
    }

    suspend fun setRecentStations(stations: List<RecentStationEntry>) {
        val json = runCatching { recentStationsAdapter.toJson(stations) }.getOrNull() ?: return
        context.radioDataStore.edit { it[Keys.RECENT_STATIONS_JSON] = json }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.radioDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setUpdateRepoSlug(slug: String) {
        context.radioDataStore.edit { it[Keys.UPDATE_REPO_SLUG] = slug.trim() }
    }

    suspend fun saveLastStation(uuid: String, name: String, streamUrl: String, freqMhz: Float?) {
        context.radioDataStore.edit { prefs ->
            prefs[Keys.LAST_UUID] = uuid
            prefs[Keys.LAST_NAME] = name
            prefs[Keys.LAST_URL] = streamUrl
            if (freqMhz != null) prefs[Keys.LAST_FREQ] = freqMhz.toString()
            else prefs.remove(Keys.LAST_FREQ)
        }
    }
}

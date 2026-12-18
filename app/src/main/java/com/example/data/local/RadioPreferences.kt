package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.PlaybackSourceMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.radioDataStore: DataStore<Preferences> by preferencesDataStore(name = "onda_libre_prefs")

data class RadioUserSettings(
    val autoAfFollowEnabled: Boolean = true,
    val carModeLargeUi: Boolean = false,
    val darkThemeEnabled: Boolean = true,
    val sourceMode: PlaybackSourceMode = PlaybackSourceMode.AUTO_NO_HEADPHONES,
    val countryCodeFilter: String = "ES",
    val manualZoneId: String? = null,
    val lastStationUuid: String? = null,
    val lastStationName: String? = null,
    val lastStationStreamUrl: String? = null,
    val lastStationFreqMhz: String? = null,
)

class RadioPreferences(private val context: Context) {

    private object Keys {
        val AUTO_AF_FOLLOW = booleanPreferencesKey("auto_af_follow")
        val CAR_MODE_LARGE = booleanPreferencesKey("car_mode_large")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val SOURCE_MODE = stringPreferencesKey("source_mode")
        val COUNTRY_CODE = stringPreferencesKey("country_code")
        val MANUAL_ZONE_ID = stringPreferencesKey("manual_zone_id")
        val LAST_UUID = stringPreferencesKey("last_station_uuid")
        val LAST_NAME = stringPreferencesKey("last_station_name")
        val LAST_URL = stringPreferencesKey("last_station_url")
        val LAST_FREQ = stringPreferencesKey("last_station_freq")
    }

    val settingsFlow: Flow<RadioUserSettings> = context.radioDataStore.data.map { prefs ->
        val modeName = prefs[Keys.SOURCE_MODE]
        val mode = PlaybackSourceMode.entries.firstOrNull { it.name == modeName }
            ?: PlaybackSourceMode.AUTO_NO_HEADPHONES
        RadioUserSettings(
            autoAfFollowEnabled = prefs[Keys.AUTO_AF_FOLLOW] ?: true,
            carModeLargeUi = prefs[Keys.CAR_MODE_LARGE] ?: false,
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: true,
            sourceMode = mode,
            countryCodeFilter = prefs[Keys.COUNTRY_CODE] ?: "ES",
            manualZoneId = prefs[Keys.MANUAL_ZONE_ID],
            lastStationUuid = prefs[Keys.LAST_UUID],
            lastStationName = prefs[Keys.LAST_NAME],
            lastStationStreamUrl = prefs[Keys.LAST_URL],
            lastStationFreqMhz = prefs[Keys.LAST_FREQ],
        )
    }

    suspend fun setAutoAfFollow(enabled: Boolean) {
        context.radioDataStore.edit { it[Keys.AUTO_AF_FOLLOW] = enabled }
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

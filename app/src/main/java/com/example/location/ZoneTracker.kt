package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.data.model.FmRegionalDirectory
import com.example.data.model.FmZone
import com.example.data.model.SpanishProvince
import com.example.data.model.SpanishProvincesDirectory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ZoneTrackingState(
    val hasLocationPermission: Boolean = false,
    val isTrackingActive: Boolean = false,
    val detectedZone: FmZone? = null,
    val detectedProvince: SpanishProvince? = null,
    val lastLatitude: Double? = null,
    val lastLongitude: Double? = null,
    val lastUpdateMs: Long = 0L,
    val statusMessage: String = "Permiso de ubicación no activado",
)

/**
 * Monitors real device coarse location while driving to automatically determine the
 * closest FM coverage zone and trigger AF (Alternative Frequency) handover.
 */
class ZoneTracker(context: Context) {

    private val appContext = context.applicationContext
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val _state = MutableStateFlow(
        ZoneTrackingState(hasLocationPermission = checkPermission())
    )
    val state: StateFlow<ZoneTrackingState> = _state.asStateFlow()

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleLocation(location)
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    fun checkPermission(): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return coarse
    }

    fun refreshPermissionState() {
        val granted = checkPermission()
        _state.value = _state.value.copy(
            hasLocationPermission = granted,
            statusMessage = when {
                !granted -> "Activa la ubicación aproximada para cambio AF automático en carretera"
                _state.value.detectedZone != null -> "GPS activo • ${_state.value.detectedZone?.displayName}"
                else -> "Buscando zona actual…"
            },
        )
    }

    @SuppressLint("MissingPermission")
    fun startTracking() {
        val granted = checkPermission()
        val lm = locationManager
        if (!granted || lm == null) {
            refreshPermissionState()
            return
        }
        stopTracking()

        // Seed with best last known location immediately
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
            LocationManager.GPS_PROVIDER,
        )
        var bestLast: Location? = null
        for (provider in providers) {
            runCatching {
                if (lm.isProviderEnabled(provider)) {
                    val loc = lm.getLastKnownLocation(provider)
                    val prev = bestLast
                    if (loc != null && (prev == null || loc.time > prev.time)) {
                        bestLast = loc
                    }
                }
            }
        }
        bestLast?.let { handleLocation(it) }

        var subscribed = false
        for (provider in listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)) {
            runCatching {
                if (lm.isProviderEnabled(provider)) {
                    lm.requestLocationUpdates(
                        provider,
                        20_000L, // Every 20s while driving
                        1_000f,  // Or every 1 km traveled
                        locationListener,
                        Looper.getMainLooper(),
                    )
                    subscribed = true
                }
            }
        }

        _state.value = _state.value.copy(
            hasLocationPermission = true,
            isTrackingActive = subscribed,
            statusMessage = if (subscribed) {
                _state.value.detectedZone?.let { "Seguimiento AF activo en ${it.displayName}" }
                    ?: "Localizando tu zona de cobertura FM…"
            } else {
                "Ubicación del dispositivo desactivada"
            },
        )
    }

    fun stopTracking() {
        locationManager?.let { lm ->
            runCatching { lm.removeUpdates(locationListener) }
        }
        _state.value = _state.value.copy(isTrackingActive = false)
    }

    private fun handleLocation(location: Location) {
        val province = SpanishProvincesDirectory.findNearest(location.latitude, location.longitude)
        val nearestZone = FmRegionalDirectory.findNearestZone(province.latitude, province.longitude)
        _state.value = ZoneTrackingState(
            hasLocationPermission = true,
            isTrackingActive = true,
            detectedZone = nearestZone,
            detectedProvince = province,
            lastLatitude = location.latitude,
            lastLongitude = location.longitude,
            lastUpdateMs = System.currentTimeMillis(),
            statusMessage = "Provincia detectada: ${province.name} (${province.community})",
        )
    }
}

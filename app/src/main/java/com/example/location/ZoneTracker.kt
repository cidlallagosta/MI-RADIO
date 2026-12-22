package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.data.model.FmRegionalDirectory
import com.example.data.model.FmZone
import com.example.data.model.SpanishProvince
import com.example.data.model.SpanishProvincesDirectory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

data class ZoneTrackingState(
    val hasLocationPermission: Boolean = false,
    val hasFinePermission: Boolean = false,
    val isSystemLocationEnabled: Boolean = true,
    val isTrackingActive: Boolean = false,
    val isSyncing: Boolean = false,
    val detectedZone: FmZone? = null,
    val detectedProvince: SpanishProvince? = null,
    val lastLatitude: Double? = null,
    val lastLongitude: Double? = null,
    val lastAccuracyMeters: Float? = null,
    val lastProvider: String? = null,
    val lastUpdateMs: Long = 0L,
    val statusMessage: String = "Permiso de ubicación no activado",
)

/**
 * Monitors real device location (Fused, GPS, Network, Passive) to lock onto the user's
 * actual Spanish province immediately on launch/sync and trigger AF handover while driving.
 */
class ZoneTracker(context: Context) {

    private val appContext = context.applicationContext
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(
        ZoneTrackingState(
            hasLocationPermission = checkPermission(),
            hasFinePermission = checkFinePermission(),
            isSystemLocationEnabled = checkSystemLocationEnabled(),
        )
    )
    val state: StateFlow<ZoneTrackingState> = _state.asStateFlow()

    private var currentCancellationSignal: CancellationSignal? = null
    private var bestCurrentLocation: Location? = null
    private var hasReceivedLiveFix: Boolean = false
    private val pendingCurrentRequests = AtomicInteger(0)

    private val syncTimeoutRunnable = Runnable {
        val cur = _state.value
        if (cur.isSyncing) {
            _state.value = cur.copy(
                isSyncing = false,
                statusMessage = when {
                    cur.detectedProvince != null -> formatProvinceStatus(
                        cur.detectedProvince,
                        cur.lastLatitude,
                        cur.lastLongitude,
                        cur.lastAccuracyMeters,
                        cur.lastProvider,
                    )
                    !checkSystemLocationEnabled() -> "La Ubicación del móvil está desactivada. Actívala en Ajustes."
                    else -> "Sin señal GPS todavía (comprueba cobertura o acerca el móvil a una ventana)"
                },
            )
        }
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (!isValidLocation(location)) return
            hasReceivedLiveFix = true
            mainHandler.removeCallbacks(syncTimeoutRunnable)
            if (shouldReplaceLocation(bestCurrentLocation, location)) {
                bestCurrentLocation = location
                handleLocation(location)
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

        override fun onProviderEnabled(provider: String) {
            // Immediately retry locking onto GPS once the user flips location ON in quick settings
            if (checkPermission()) {
                startTracking(forceImmediateSync = true)
            }
        }

        override fun onProviderDisabled(provider: String) {
            refreshPermissionState()
        }
    }

    fun checkFinePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun checkPermission(): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || checkFinePermission()
    }

    fun checkSystemLocationEnabled(): Boolean {
        val lm = locationManager ?: return false
        return runCatching { LocationManagerCompat.isLocationEnabled(lm) }.getOrDefault(true)
    }

    fun refreshPermissionState() {
        val granted = checkPermission()
        val fine = checkFinePermission()
        val sysEnabled = checkSystemLocationEnabled()
        val cur = _state.value
        _state.value = cur.copy(
            hasLocationPermission = granted,
            hasFinePermission = fine,
            isSystemLocationEnabled = sysEnabled,
            statusMessage = when {
                !granted -> "Activa la ubicación para detectar tu provincia real por GPS"
                !sysEnabled -> "La Ubicación del móvil está desactivada. Actívala en Ajustes."
                cur.detectedProvince != null -> formatProvinceStatus(
                    cur.detectedProvince,
                    cur.lastLatitude,
                    cur.lastLongitude,
                    cur.lastAccuracyMeters,
                    cur.lastProvider,
                )
                cur.isSyncing -> "Buscando señal GPS real…"
                else -> "Pulsa Sincronizar GPS para detectar tu provincia actual"
            },
        )
    }

    @Synchronized
    @SuppressLint("MissingPermission")
    fun startTracking(forceImmediateSync: Boolean = false) {
        val granted = checkPermission()
        val fine = checkFinePermission()
        val lm = locationManager
        val sysEnabled = checkSystemLocationEnabled()

        if (!granted || lm == null) {
            _state.value = _state.value.copy(
                hasLocationPermission = false,
                hasFinePermission = false,
                isSystemLocationEnabled = sysEnabled,
                isTrackingActive = false,
                isSyncing = false,
                statusMessage = if (lm == null) {
                    "Servicio de ubicación no disponible en este dispositivo"
                } else {
                    "Permiso de ubicación no activado"
                },
            )
            return
        }

        if (!sysEnabled) {
            stopTracking()
            _state.value = _state.value.copy(
                hasLocationPermission = true,
                hasFinePermission = fine,
                isSystemLocationEnabled = false,
                isTrackingActive = false,
                isSyncing = false,
                statusMessage = "La Ubicación del móvil está desactivada. Actívala en Ajustes.",
            )
            return
        }

        stopTracking()
        hasReceivedLiveFix = false
        pendingCurrentRequests.set(0)
        if (forceImmediateSync) {
            bestCurrentLocation = null
        }

        val knownProviders = runCatching { lm.allProviders.toSet() }.getOrDefault(emptySet())

        // Prefer freshest & most accurate valid last-known fix across all available providers
        val candidateProviders = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            if (fine) {
                add(LocationManager.GPS_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
            if (fine && knownProviders.isNotEmpty()) {
                addAll(knownProviders)
            }
        }.distinct()

        var bestLast: Location? = null
        for (provider in candidateProviders) {
            runCatching {
                val loc = lm.getLastKnownLocation(provider)
                if (loc != null && isValidLocation(loc) && shouldReplaceLocation(bestLast, loc)) {
                    bestLast = loc
                }
            }
        }
        bestLast?.let {
            bestCurrentLocation = it
            handleLocation(it)
        }

        val activeProviders = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            if (fine) {
                add(LocationManager.GPS_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
        }.distinct().filter { knownProviders.isEmpty() || it in knownProviders }

        var subscribed = false
        var anyProviderEnabled = false
        val mainExecutor = ContextCompat.getMainExecutor(appContext)
        val cancelSignal = CancellationSignal()
        currentCancellationSignal = cancelSignal

        // 1) Request immediate one-shot fix on Android 11+ (fastest lock on real phones!)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            for (provider in activeProviders) {
                runCatching {
                    val enabled = lm.isProviderEnabled(provider)
                    if (enabled) {
                        anyProviderEnabled = true
                        pendingCurrentRequests.incrementAndGet()
                        lm.getCurrentLocation(provider, cancelSignal, mainExecutor) { loc ->
                            val remaining = pendingCurrentRequests.decrementAndGet()
                            if (loc != null && isValidLocation(loc)) {
                                hasReceivedLiveFix = true
                                mainHandler.removeCallbacks(syncTimeoutRunnable)
                                if (shouldReplaceLocation(bestCurrentLocation, loc)) {
                                    bestCurrentLocation = loc
                                    handleLocation(loc)
                                } else {
                                    _state.value = _state.value.copy(isSyncing = false)
                                }
                            } else if (remaining <= 0 && !hasReceivedLiveFix) {
                                mainHandler.removeCallbacks(syncTimeoutRunnable)
                                val cur = _state.value
                                _state.value = cur.copy(
                                    isSyncing = false,
                                    statusMessage = cur.detectedProvince?.let { p ->
                                        formatProvinceStatus(p, cur.lastLatitude, cur.lastLongitude, cur.lastAccuracyMeters, cur.lastProvider)
                                    } ?: "Sin señal GPS todavía (comprueba cobertura o acerca el móvil a una ventana)",
                                )
                            }
                        }
                        subscribed = true
                    }
                }
            }
        }

        // 2) Continuous updates for AF handover while driving (tight interval until first fix)
        val minTimeMs = if (forceImmediateSync || bestLast == null) 2_000L else 15_000L
        val minDistM = if (forceImmediateSync || bestLast == null) 0f else 500f
        for (provider in activeProviders) {
            runCatching {
                if (lm.isProviderEnabled(provider)) {
                    anyProviderEnabled = true
                    lm.requestLocationUpdates(
                        provider,
                        minTimeMs,
                        minDistM,
                        locationListener,
                        Looper.getMainLooper(),
                    )
                    subscribed = true
                }
            }
        }

        val syncing = subscribed && (forceImmediateSync || bestLast == null)
        if (syncing) {
            mainHandler.removeCallbacks(syncTimeoutRunnable)
            mainHandler.postDelayed(syncTimeoutRunnable, 20_000L)
        }

        val cur = _state.value
        _state.value = cur.copy(
            hasLocationPermission = true,
            hasFinePermission = fine,
            isSystemLocationEnabled = true,
            isTrackingActive = subscribed,
            isSyncing = syncing,
            statusMessage = when {
                cur.detectedProvince != null && !syncing ->
                    formatProvinceStatus(cur.detectedProvince, cur.lastLatitude, cur.lastLongitude, cur.lastAccuracyMeters, cur.lastProvider)
                subscribed -> "Buscando señal GPS real…"
                !anyProviderEnabled -> "Activa la Ubicación/GPS en los ajustes del móvil"
                else -> "No se pudo iniciar el proveedor GPS"
            },
        )
    }

    @Synchronized
    fun stopTracking() {
        mainHandler.removeCallbacks(syncTimeoutRunnable)
        runCatching { currentCancellationSignal?.cancel() }
        currentCancellationSignal = null
        pendingCurrentRequests.set(0)
        locationManager?.let { lm ->
            runCatching { lm.removeUpdates(locationListener) }
        }
        _state.value = _state.value.copy(isTrackingActive = false, isSyncing = false)
    }

    private fun handleLocation(location: Location) {
        val province = SpanishProvincesDirectory.findNearest(location.latitude, location.longitude)
        val nearestZone = FmRegionalDirectory.findNearestZone(province.latitude, province.longitude)
        val accuracy = if (location.hasAccuracy()) location.accuracy else null
        val providerLabel = formatProviderName(location.provider)
        _state.value = ZoneTrackingState(
            hasLocationPermission = true,
            hasFinePermission = checkFinePermission(),
            isSystemLocationEnabled = true,
            isTrackingActive = true,
            isSyncing = false,
            detectedZone = nearestZone,
            detectedProvince = province,
            lastLatitude = location.latitude,
            lastLongitude = location.longitude,
            lastAccuracyMeters = accuracy,
            lastProvider = providerLabel,
            lastUpdateMs = System.currentTimeMillis(),
            statusMessage = formatProvinceStatus(province, location.latitude, location.longitude, accuracy, providerLabel),
        )
    }

    private fun formatProviderName(provider: String?): String? = when (provider) {
        LocationManager.GPS_PROVIDER -> "GPS"
        LocationManager.NETWORK_PROVIDER -> "Red"
        "fused" -> "Fused"
        LocationManager.PASSIVE_PROVIDER -> "Sistema"
        else -> provider
    }

    private fun formatProvinceStatus(
        province: SpanishProvince,
        lat: Double?,
        lon: Double?,
        accuracyMeters: Float? = null,
        provider: String? = null,
    ): String {
        val prefix = if (!provider.isNullOrBlank()) "$provider: " else "GPS: "
        val coords = if (lat != null && lon != null) {
            " • ${String.format(Locale.US, "%.2f, %.2f", lat, lon)}"
        } else {
            ""
        }
        val acc = if (accuracyMeters != null && accuracyMeters.isFinite() && accuracyMeters > 0f) {
            val rounded = accuracyMeters.toInt()
            if (rounded >= 1000) " (±${rounded / 1000} km)" else " (±$rounded m)"
        } else {
            ""
        }
        return "$prefix${province.name} (${province.community})$coords$acc"
    }

    companion object {
        private const val TWO_MINUTES_MS = 120_000L

        internal fun isValidLocation(location: Location): Boolean {
            val lat = location.latitude
            val lon = location.longitude
            if (!lat.isFinite() || !lon.isFinite()) return false
            if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return false
            // Reject Null Island (0, 0) reported by uninitialized car head unit / MediaTek GPS chips
            if (abs(lat) < 0.01 && abs(lon) < 0.01) return false
            return true
        }

        internal fun shouldReplaceLocation(current: Location?, candidate: Location): Boolean {
            if (current == null) return true
            val timeDelta = candidate.time - current.time
            val isSignificantlyNewer = timeDelta > TWO_MINUTES_MS
            val isSignificantlyOlder = timeDelta < -TWO_MINUTES_MS
            val isNewer = timeDelta > 0

            if (isSignificantlyNewer) return true
            if (isSignificantlyOlder) return false

            val hasAccCand = candidate.hasAccuracy()
            val hasAccCur = current.hasAccuracy()
            if (hasAccCand && hasAccCur) {
                val accuracyDelta = candidate.accuracy - current.accuracy
                // Protect an accurate GPS fix (<500 m) from being overwritten by a coarse IP/cell fix (>5 km)
                if (current.accuracy < 500f && candidate.accuracy > 5_000f) return false
                if (accuracyDelta < 0) return true
                if (isNewer && accuracyDelta <= 200f) return true
            }
            return isNewer
        }
    }
}

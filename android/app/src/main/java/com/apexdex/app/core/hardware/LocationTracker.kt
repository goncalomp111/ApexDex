package com.apexdex.app.core.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import com.apexdex.app.core.device.BatteryMonitor
import com.apexdex.app.core.device.DeviceAdaptationProvider
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class LocationPoint(
    val latitude: Double,
    val longitude: Double,
    val speedKmh: Double,
    val speedMps: Double = speedKmh / 3.6,
    val accuracyMeters: Float = 0f,
    val altitudeMeters: Double = 0.0,
    val timestampMs: Long = System.currentTimeMillis()
)

interface LocationProvider {
    suspend fun getCurrentLocation(): LocationPoint?
}

class LocationTracker(
    private val context: Context,
    private val batteryMonitor: BatteryMonitor,
    private val adaptationProvider: DeviceAdaptationProvider? = null
) : LocationProvider {
    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context.applicationContext)

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    override suspend fun getCurrentLocation(): LocationPoint? {
        if (!hasLocationPermission()) return null

        val eco = adaptationProvider?.profile?.value?.isEcoMode ?: batteryMonitor.batteryState.value.isLowBattery
        val priority = if (eco) {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        } else {
            Priority.PRIORITY_HIGH_ACCURACY
        }

        return suspendCancellableCoroutine { cont ->
            val cts = CancellationTokenSource()
            cont.invokeOnCancellation { cts.cancel() }

            fusedClient.getCurrentLocation(priority, cts.token)
                .addOnSuccessListener { loc: Location? ->
                    if (cont.isActive) {
                        cont.resume(loc?.toLocationPoint())
                    }
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
                .addOnCanceledListener {
                    if (cont.isActive) cont.resume(null)
                }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun locationUpdates(): Flow<LocationPoint> {
        val ecoFlow = adaptationProvider?.profile
            ?.map { it.isEcoMode }
            ?.distinctUntilChanged()
            ?: flowOf(batteryMonitor.batteryState.value.isLowBattery)

        return ecoFlow.flatMapLatest { isEco ->
            locationUpdatesForMode(isEco)
        }
    }

    @SuppressLint("MissingPermission")
    private fun locationUpdatesForMode(isEco: Boolean): Flow<LocationPoint> = callbackFlow {
        if (!hasLocationPermission()) {
            close()
            return@callbackFlow
        }

        val profile = adaptationProvider?.profile?.value
        val priority = if (isEco) {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        } else {
            Priority.PRIORITY_HIGH_ACCURACY
        }
        val intervalMs = if (isEco) (profile?.gpsIntervalMs ?: 6_000L) else 2_000L
        val minIntervalMs = if (isEco) (profile?.gpsMinIntervalMs ?: 3_000L) else 1_000L

        val request = LocationRequest.Builder(priority, intervalMs)
            .setMinUpdateIntervalMillis(minIntervalMs)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                for (loc in result.locations) {
                    // Ignora pontos GPS com baixa precisão (> 30 metros)
                    if (loc.hasAccuracy() && loc.accuracy > MAX_ACCEPTABLE_ACCURACY_METERS) continue
                    trySend(loc.toLocationPoint())
                }
            }
        }

        fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())

        awaitClose {
            fusedClient.removeLocationUpdates(callback)
        }
    }

    private fun Location.toLocationPoint(): LocationPoint {
        val speedMps = if (hasSpeed()) speed.toDouble().coerceAtLeast(0.0) else 0.0
        val speedKmh = speedMps * 3.6
        val acc = if (hasAccuracy()) accuracy else 0f
        val alt = if (hasAltitude()) altitude else 0.0
        return LocationPoint(
            latitude = latitude,
            longitude = longitude,
            speedKmh = speedKmh,
            speedMps = speedMps,
            accuracyMeters = acc,
            altitudeMeters = alt,
            timestampMs = time.takeIf { it > 0 } ?: System.currentTimeMillis()
        )
    }

    companion object {
        const val MAX_ACCEPTABLE_ACCURACY_METERS = 30f
        const val MIN_STATIONARY_DISTANCE_METERS = 2.0f
        const val STATIONARY_SPEED_MPS_THRESHOLD = 0.5

        fun distanceMetersBetween(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
            val results = FloatArray(1)
            val androidDist = runCatching {
                Location.distanceBetween(lat1, lon1, lat2, lon2, results)
                results[0]
            }.getOrNull()
            if (androidDist != null && androidDist > 0f) {
                return androidDist
            }
            return (haversineKm(lat1, lon1, lat2, lon2) * 1000.0).toFloat()
        }

        fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return r * c
        }
    }
}

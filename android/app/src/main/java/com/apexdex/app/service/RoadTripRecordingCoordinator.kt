package com.apexdex.app.service

import com.apexdex.app.core.hardware.AccelerometerSample
import com.apexdex.app.core.hardware.LocationPoint
import com.apexdex.app.core.hardware.LocationTracker
import com.apexdex.app.core.hardware.RoadSmoothnessLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

enum class RecordingStatus {
    IDLE,
    RECORDING,
    PAUSED,
    FINISHED
}

data class RecordedRoutePoint(
    val lat: Double,
    val lng: Double,
    val alt: Double = 0.0,
    val speedKmh: Double,
    val gForce: Double,
    val timestamp: Long = System.currentTimeMillis()
)

data class RecordingMetrics(
    val status: RecordingStatus = RecordingStatus.IDLE,
    val elapsedSeconds: Long = 0L,
    val distanceKm: Double = 0.0,
    val avgSpeedKmh: Double = 0.0,
    val currentGForce: Double = 0.0,
    val maxGForce: Double = 0.0,
    val smoothnessScore: Double = 95.0,
    val smoothnessLevel: RoadSmoothnessLevel = RoadSmoothnessLevel.SUAVE,
    val lastLatitude: Double? = null,
    val lastLongitude: Double? = null,
    val routePoints: List<RecordedRoutePoint> = emptyList()
) {
    fun toRoutePointsJson(): String? {
        if (routePoints.isEmpty()) return null
        val simplified = simplifyRoutePoints(routePoints, maxPoints = 500)
        val arr = JSONArray()
        simplified.forEach { pt ->
            val speedRounded = String.format(java.util.Locale.US, "%.1f", pt.speedKmh).toDouble()
            val obj = JSONObject().apply {
                put("lat", pt.lat)
                put("lng", pt.lng)
                put("alt", String.format(java.util.Locale.US, "%.1f", pt.alt).toDouble())
                put("speedKmh", speedRounded)
                put("speed", speedRounded)
                put("g", String.format(java.util.Locale.US, "%.2f", pt.gForce).toDouble())
                put("timestamp", pt.timestamp)
            }
            arr.put(obj)
        }
        return arr.toString()
    }
}

internal fun simplifyRoutePoints(
    points: List<RecordedRoutePoint>,
    maxPoints: Int = 500
): List<RecordedRoutePoint> {
    if (points.size <= maxPoints || maxPoints < 2) return points
    val result = ArrayList<RecordedRoutePoint>(maxPoints)
    val lastIndex = points.lastIndex
    val step = lastIndex.toDouble() / (maxPoints - 1).toDouble()
    var prevIdx = -1
    for (i in 0 until maxPoints) {
        val idx = (i * step).toInt().coerceIn(0, lastIndex)
        if (idx != prevIdx) {
            result.add(points[idx])
            prevIdx = idx
        }
    }
    if (result.lastOrNull() !== points.last()) {
        result[result.lastIndex] = points.last()
    }
    return result
}

interface RecordingController {
    val metrics: StateFlow<RecordingMetrics>
    fun startFresh()
    fun pause()
    fun resume()
    fun finish()
    fun reset()
}

class RoadTripRecordingCoordinator : RecordingController {
    private val _metrics = MutableStateFlow(RecordingMetrics())
    override val metrics: StateFlow<RecordingMetrics> = _metrics.asStateFlow()

    private var lastPoint: LocationPoint? = null

    override fun startFresh() {
        lastPoint = null
        _metrics.value = RecordingMetrics(status = RecordingStatus.RECORDING)
    }

    override fun pause() {
        _metrics.update { current ->
            if (current.status == RecordingStatus.RECORDING) {
                current.copy(status = RecordingStatus.PAUSED)
            } else {
                current
            }
        }
    }

    override fun resume() {
        _metrics.update { current ->
            if (current.status == RecordingStatus.PAUSED) {
                current.copy(status = RecordingStatus.RECORDING)
            } else {
                current
            }
        }
    }

    override fun finish() {
        _metrics.update { current ->
            if (current.status == RecordingStatus.RECORDING || current.status == RecordingStatus.PAUSED) {
                current.copy(status = RecordingStatus.FINISHED)
            } else {
                current
            }
        }
    }

    override fun reset() {
        lastPoint = null
        _metrics.value = RecordingMetrics(status = RecordingStatus.IDLE)
    }

    fun tickSecond() {
        _metrics.update { current ->
            if (current.status != RecordingStatus.RECORDING) return@update current
            val nextSec = current.elapsedSeconds + 1L
            val avgSpeed = if (nextSec > 0L && current.distanceKm > 0.0) {
                (current.distanceKm / (nextSec / 3600.0)).coerceAtMost(350.0)
            } else {
                current.avgSpeedKmh
            }
            current.copy(elapsedSeconds = nextSec, avgSpeedKmh = avgSpeed)
        }
    }

    fun onNewLocation(point: LocationPoint) {
        _metrics.update { current ->
            if (current.status != RecordingStatus.RECORDING) return@update current

            // Filtra pontos com baixa precisão (> 30 m)
            if (point.accuracyMeters > LocationTracker.MAX_ACCEPTABLE_ACCURACY_METERS) {
                return@update current
            }

            val prev = lastPoint
            val addedKm: Double
            if (prev != null) {
                val distanceMeters = LocationTracker.distanceMetersBetween(
                    prev.latitude,
                    prev.longitude,
                    point.latitude,
                    point.longitude
                )
                // Filtra micro-oscilações parado (< 2 m quando velocidade < 0.5 m/s) e saltos GPS (> 2 km)
                val isStationaryJitter = distanceMeters < LocationTracker.MIN_STATIONARY_DISTANCE_METERS &&
                    point.speedMps < LocationTracker.STATIONARY_SPEED_MPS_THRESHOLD
                if (isStationaryJitter || distanceMeters > 2000f) {
                    return@update current.copy(
                        lastLatitude = point.latitude,
                        lastLongitude = point.longitude
                    )
                }
                addedKm = distanceMeters / 1000.0
            } else {
                addedKm = 0.0
            }

            lastPoint = point
            val newDistance = current.distanceKm + addedKm
            val avgSpeed = if (current.elapsedSeconds > 0L && newDistance > 0.0) {
                (newDistance / (current.elapsedSeconds / 3600.0)).coerceAtMost(350.0)
            } else {
                point.speedKmh
            }

            val updatedPoints = current.routePoints + RecordedRoutePoint(
                lat = point.latitude,
                lng = point.longitude,
                alt = point.altitudeMeters,
                speedKmh = point.speedKmh,
                gForce = current.currentGForce,
                timestamp = point.timestampMs
            )

            current.copy(
                distanceKm = newDistance,
                avgSpeedKmh = avgSpeed,
                lastLatitude = point.latitude,
                lastLongitude = point.longitude,
                routePoints = updatedPoints
            )
        }
    }

    fun onNewAccelerometer(sample: AccelerometerSample) {
        _metrics.update { current ->
            if (current.status != RecordingStatus.RECORDING) return@update current
            current.copy(
                currentGForce = sample.currentGForce,
                maxGForce = maxOf(current.maxGForce, sample.maxGForce),
                smoothnessScore = sample.smoothnessScore,
                smoothnessLevel = sample.smoothnessLevel
            )
        }
    }
}

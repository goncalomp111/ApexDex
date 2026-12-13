package com.apexdex.app.core.hardware

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.apexdex.app.core.device.DeviceAdaptationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlin.math.abs
import kotlin.math.sqrt

enum class RoadSmoothnessLevel(val labelPt: String) {
    SUAVE("Suave"),
    MODERADO("Moderado"),
    IRREGULAR("Irregular")
}

data class AccelerometerSample(
    val currentGForce: Double = 0.0,
    val maxGForce: Double = 0.0,
    val smoothnessScore: Double = 95.0,
    val smoothnessLevel: RoadSmoothnessLevel = RoadSmoothnessLevel.SUAVE
)

class AccelerometerMonitor(
    context: Context,
    private val adaptationProvider: DeviceAdaptationProvider? = null
) {

    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    fun isSensorAvailable(): Boolean {
        return sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) != null ||
            sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeAcceleration(): Flow<AccelerometerSample> {
        val ecoFlow = adaptationProvider?.profile
            ?.map { it.isEcoMode }
            ?.distinctUntilChanged()
            ?: flowOf(false)

        return ecoFlow.flatMapLatest { isEco ->
            val delay = if (isEco) SensorManager.SENSOR_DELAY_NORMAL else SensorManager.SENSOR_DELAY_UI
            observeAccelerationWithDelay(delay)
        }
    }

    private fun observeAccelerationWithDelay(samplingDelay: Int): Flow<AccelerometerSample> = callbackFlow {
        val linearSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        val fallbackAccel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val activeSensor = linearSensor ?: fallbackAccel

        if (activeSensor == null) {
            trySend(AccelerometerSample())
            close()
            return@callbackFlow
        }

        val usesRawFallback = (linearSensor == null)
        val gravity = FloatArray(3)
        val alpha = 0.8f

        var maxG = 0.0
        var prevMag = 0.0
        val recentDeltas = ArrayDeque<Double>(30)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val ax: Float
                val ay: Float
                val az: Float
                if (usesRawFallback) {
                    gravity[0] = alpha * gravity[0] + (1f - alpha) * event.values[0]
                    gravity[1] = alpha * gravity[1] + (1f - alpha) * event.values[1]
                    gravity[2] = alpha * gravity[2] + (1f - alpha) * event.values[2]
                    ax = event.values[0] - gravity[0]
                    ay = event.values[1] - gravity[1]
                    az = event.values[2] - gravity[2]
                } else {
                    ax = event.values[0]
                    ay = event.values[1]
                    az = event.values[2]
                }

                val magMs2 = sqrt((ax * ax + ay * ay + az * az).toDouble())
                val gForce = (magMs2 / 9.80665).coerceIn(0.0, 5.0)
                if (gForce > maxG) maxG = gForce

                val delta = abs(gForce - prevMag)
                prevMag = gForce
                if (recentDeltas.size >= 30) recentDeltas.removeFirst()
                recentDeltas.addLast(delta)

                val avgJitter = if (recentDeltas.isNotEmpty()) recentDeltas.average() else 0.0
                val smoothnessScore = (100.0 - (avgJitter * 160.0)).coerceIn(20.0, 100.0)
                val level = when {
                    smoothnessScore >= 80.0 -> RoadSmoothnessLevel.SUAVE
                    smoothnessScore >= 55.0 -> RoadSmoothnessLevel.MODERADO
                    else -> RoadSmoothnessLevel.IRREGULAR
                }

                trySend(
                    AccelerometerSample(
                        currentGForce = gForce,
                        maxGForce = maxG,
                        smoothnessScore = smoothnessScore,
                        smoothnessLevel = level
                    )
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, activeSensor, samplingDelay)

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }
}

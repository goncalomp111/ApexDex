package com.apexdex.app.core.device

import android.hardware.SensorManager
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class FidelityMode(val labelPt: String) {
    FULL("Máxima Fidelidade"),
    ECO("Modo Eco")
}

data class DeviceAdaptationProfile(
    val fidelityMode: FidelityMode = FidelityMode.FULL,
    val isLowBattery: Boolean = false,
    val isPowerSaveMode: Boolean = false,
    val batteryPercent: Int = 100,
    val connectionType: ConnectionType = ConnectionType.WIFI,
    val isMetered: Boolean = false,
    val isOffline: Boolean = false,
    val gpsIntervalMs: Long = 2_000L,
    val gpsMinIntervalMs: Long = 1_000L,
    val accelerometerDelay: Int = SensorManager.SENSOR_DELAY_UI,
    val coilTargetSizePx: Int = 1440
) {
    val isEcoMode: Boolean
        get() = fidelityMode == FidelityMode.ECO

    val ecoBannerMessage: String?
        get() = if (!isEcoMode) {
            null
        } else {
            val reasons = buildList {
                if (isPowerSaveMode) add("poupança de bateria")
                else if (isLowBattery) add("bateria a $batteryPercent%")
                if (connectionType == ConnectionType.CELLULAR || isMetered) add("dados móveis")
                if (isOffline) add("offline")
            }.joinToString(" · ")
            if (reasons.isNotBlank()) {
                "Modo Eco Ativo ($reasons): Telemetria e imagens otimizadas"
            } else {
                "Modo Eco Ativo: Telemetria e imagens otimizadas"
            }
        }
}

interface DeviceAdaptationProvider {
    val profile: StateFlow<DeviceAdaptationProfile>
}

val LocalImageTargetSizePx = staticCompositionLocalOf { 1440 }

class DeviceAdaptationMonitor(
    batteryStatusProvider: BatteryStatusProvider,
    networkStatusProvider: NetworkStatusProvider
) : DeviceAdaptationProvider {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val profile: StateFlow<DeviceAdaptationProfile> = combine(
        batteryStatusProvider.batteryState,
        networkStatusProvider.networkStatus
    ) { battery, network ->
        val isCellularOrMetered = network.connectionType == ConnectionType.CELLULAR || network.isMetered
        val isOffline = !network.isConnected
        val isEco = battery.isLowBattery || isCellularOrMetered || isOffline

        DeviceAdaptationProfile(
            fidelityMode = if (isEco) FidelityMode.ECO else FidelityMode.FULL,
            isLowBattery = battery.isLowBattery,
            isPowerSaveMode = battery.isPowerSaveMode,
            batteryPercent = battery.levelPercent,
            connectionType = network.connectionType,
            isMetered = network.isMetered,
            isOffline = isOffline,
            gpsIntervalMs = if (isEco) 6_000L else 2_000L,
            gpsMinIntervalMs = if (isEco) 3_000L else 1_000L,
            accelerometerDelay = if (isEco) SensorManager.SENSOR_DELAY_NORMAL else SensorManager.SENSOR_DELAY_UI,
            coilTargetSizePx = if (isEco) 640 else 1440
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = DeviceAdaptationProfile()
    )
}

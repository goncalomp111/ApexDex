package com.apexdex.app.core.device

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BatteryState(
    val levelPercent: Int = 100,
    val isPowerSaveMode: Boolean = false,
    val isCharging: Boolean = false
) {
    val isLowBattery: Boolean get() = levelPercent < 20 || isPowerSaveMode
}

interface BatteryStatusProvider {
    val batteryState: StateFlow<BatteryState>
}

class BatteryMonitor(private val context: Context) : BatteryStatusProvider {

    private val appContext = context.applicationContext
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

    private val _batteryState = MutableStateFlow(readBatteryState())
    override val batteryState: StateFlow<BatteryState> = _batteryState.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            _batteryState.value = readBatteryState(intent)
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        runCatching { appContext.registerReceiver(receiver, filter) }
    }

    private fun readBatteryState(intent: Intent? = null): BatteryState {
        val levelFromManager = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val level = if (intent != null) {
            val rawLevel = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (rawLevel >= 0 && scale > 0) (rawLevel * 100) / scale else levelFromManager
        } else {
            levelFromManager
        }.coerceIn(0, 100)

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            batteryManager.isCharging

        return BatteryState(
            levelPercent = level,
            isPowerSaveMode = powerManager.isPowerSaveMode,
            isCharging = isCharging
        )
    }

    fun unregister() {
        runCatching { appContext.unregisterReceiver(receiver) }
    }
}

package com.apexdex.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.apexdex.app.ApexDexApplication
import com.apexdex.app.MainActivity
import com.apexdex.app.core.util.formatDistance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale

class RoadTripRecordingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var collectorJob: Job? = null

    private val coordinator by lazy {
        (application as ApexDexApplication).container.recordingCoordinator
    }
    private val locationTracker by lazy {
        (application as ApexDexApplication).container.locationTracker
    }
    private val accelerometerMonitor by lazy {
        (application as ApexDexApplication).container.accelerometerMonitor
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTracking()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                ensureNotificationChannel()
                val initialNotification = buildNotification(coordinator.metrics.value)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        initialNotification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                    )
                } else {
                    startForeground(NOTIFICATION_ID, initialNotification)
                }
                startTracking()
                return START_STICKY
            }
        }
    }

    private fun startTracking() {
        if (collectorJob != null) return

        collectorJob = serviceScope.launch {
            // Timer 1s + atualização da notificação
            launch {
                while (true) {
                    delay(1_000L)
                    coordinator.tickSecond()
                    val m = coordinator.metrics.value
                    updateNotification(m)
                    if (m.status == RecordingStatus.FINISHED || m.status == RecordingStatus.IDLE) {
                        stopSelf()
                        break
                    }
                }
            }

            // GPS
            launch {
                locationTracker.locationUpdates().collectLatest { pt ->
                    coordinator.onNewLocation(pt)
                }
            }

            // Acelerómetro
            launch {
                accelerometerMonitor.observeAcceleration().collectLatest { sample ->
                    coordinator.onNewAccelerometer(sample)
                }
            }
        }
    }

    private fun stopTracking() {
        collectorJob?.cancel()
        collectorJob = null
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Telemetria Road Trip ao Vivo",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Apresenta tempo decorrido, distância e força G durante a gravação."
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(metrics: RecordingMetrics) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(metrics))
    }

    private fun buildNotification(metrics: RecordingMetrics): Notification {
        val mins = metrics.elapsedSeconds / 60
        val secs = metrics.elapsedSeconds % 60
        val stateLabel = if (metrics.status == RecordingStatus.PAUSED) "Em pausa" else "A gravar"
        val contentText = String.format(
            Locale.US,
            "%s · %02d:%02d · %s · %.2f G",
            stateLabel,
            mins,
            secs,
            formatDistance(metrics.distanceKm),
            metrics.maxGForce
        )

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("ApexDex · Road Trip ao Vivo")
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    override fun onDestroy() {
        stopTracking()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "apexdex_telemetry_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.apexdex.app.ACTION_START_RECORDING"
        const val ACTION_STOP = "com.apexdex.app.ACTION_STOP_RECORDING"

        fun start(context: Context) {
            val intent = Intent(context, RoadTripRecordingService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, RoadTripRecordingService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}

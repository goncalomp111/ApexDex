package com.apexdex.app

import android.app.Application
import com.apexdex.app.core.sync.NotificationPollWorker
import com.apexdex.app.core.sync.PendingUploadWorker
import org.osmdroid.config.Configuration
import java.io.File

class ApexDexApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidBasePath = File(cacheDir, "osmdroid").apply { mkdirs() }
            osmdroidTileCache = File(osmdroidBasePath, "tiles").apply { mkdirs() }
        }
        container = AppContainer(this)
        container.notificationManager.ensureChannelRegistered()
        NotificationPollWorker.schedulePeriodic(this)
        NotificationPollWorker.runOnce(this)
        PendingUploadWorker.schedulePeriodic(this)
    }

    override fun onTerminate() {
        super.onTerminate()
        container.connectivityObserver.unregister()
        container.batteryMonitor.unregister()
    }
}

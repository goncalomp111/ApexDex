package com.apexdex.app

import android.content.Context
import com.apexdex.app.core.database.ApexDexDatabase
import com.apexdex.app.core.datastore.SessionAndPreferencesManager
import com.apexdex.app.core.device.BatteryMonitor
import com.apexdex.app.core.device.ConnectivityObserver
import com.apexdex.app.core.device.DeviceAdaptationMonitor
import com.apexdex.app.core.hardware.AccelerometerMonitor
import com.apexdex.app.core.hardware.CameraAndFileHelper
import com.apexdex.app.core.hardware.LocationTracker
import com.apexdex.app.core.hardware.VehicleAiScanner
import com.apexdex.app.core.network.ApexDexApiService
import com.apexdex.app.core.network.NetworkModule
import com.apexdex.app.core.notifications.ApexDexNotificationManager
import com.apexdex.app.core.sync.PendingUploadWorker
import com.apexdex.app.data.repository.AnalyticsRepository
import com.apexdex.app.data.repository.AuthRepository
import com.apexdex.app.data.repository.ContentRepository
import com.apexdex.app.data.repository.DefaultAnalyticsRepository
import com.apexdex.app.data.repository.DefaultAuthRepository
import com.apexdex.app.data.repository.DefaultContentRepository
import com.apexdex.app.data.repository.DefaultNotificationRepository
import com.apexdex.app.data.repository.DefaultSocialRepository
import com.apexdex.app.data.repository.DefaultUserRepository
import com.apexdex.app.data.repository.NotificationRepository
import com.apexdex.app.data.repository.SocialRepository
import com.apexdex.app.data.repository.UserRepository
import com.apexdex.app.service.RoadTripRecordingCoordinator

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val sessionManager = SessionAndPreferencesManager(appContext)
    val database = ApexDexDatabase.create(appContext)
    val apiService: ApexDexApiService = NetworkModule.createApiService(sessionManager)

    val connectivityObserver = ConnectivityObserver(appContext)
    val batteryMonitor = BatteryMonitor(appContext)
    val deviceAdaptationMonitor = DeviceAdaptationMonitor(batteryMonitor, connectivityObserver)

    val locationTracker = LocationTracker(appContext, batteryMonitor, deviceAdaptationMonitor)
    val accelerometerMonitor = AccelerometerMonitor(appContext, deviceAdaptationMonitor)
    val cameraAndFileHelper = CameraAndFileHelper(appContext, connectivityObserver, batteryMonitor)
    val vehicleAiScanner = VehicleAiScanner(appContext)
    val recordingCoordinator = RoadTripRecordingCoordinator()
    val notificationManager = ApexDexNotificationManager(appContext)

    val authRepository: AuthRepository = DefaultAuthRepository(
        api = apiService,
        userDao = database.userDao(),
        sessionManager = sessionManager
    )

    val contentRepository: ContentRepository = DefaultContentRepository(
        api = apiService,
        contentDao = database.contentDao(),
        pendingUploadDao = database.pendingUploadDao(),
        draftDao = database.draftDao(),
        networkStatusProvider = connectivityObserver,
        scheduleOfflineSync = { PendingUploadWorker.enqueue(appContext) }
    )

    val userRepository: UserRepository = DefaultUserRepository(
        api = apiService,
        userDao = database.userDao(),
        sessionManager = sessionManager
    )

    val socialRepository: SocialRepository = DefaultSocialRepository(
        api = apiService,
        collectionDao = database.collectionDao(),
        contentDao = database.contentDao(),
        pendingSocialActionDao = database.pendingSocialActionDao(),
        networkStatusProvider = connectivityObserver,
        scheduleOfflineSync = { PendingUploadWorker.enqueue(appContext) }
    )

    val analyticsRepository: AnalyticsRepository = DefaultAnalyticsRepository(
        api = apiService
    )

    val notificationRepository: NotificationRepository = DefaultNotificationRepository(
        api = apiService,
        notificationDao = database.notificationDao()
    )
}

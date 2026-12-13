package com.apexdex.app.core.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.apexdex.app.ApexDexApplication
import com.apexdex.app.data.repository.toDomain
import com.apexdex.app.data.repository.toEntity
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class NotificationPollWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as ApexDexApplication).container
        val session = container.sessionManager.sessionFlow.first()
        val userId = session.userId ?: return Result.success()

        return try {
            val notificationDao = container.database.notificationDao()
            val knownIds = notificationDao.getExistingIdsForUser(userId).toSet()

            val response = container.apiService.getNotifications(userId)
            val entities = response.notifications.map { it.toEntity() }
            notificationDao.upsertAll(entities)

            // Dispara notificação local apenas para novos eventos não lidos ainda não vistos localmente
            entities
                .filter { !it.isRead && it.id !in knownIds }
                .take(3)
                .forEach { entity ->
                    container.notificationManager.notifySocialEvent(entity.toDomain())
                }

            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "apexdex_notification_poll_periodic"
        private const val ONE_TIME_WORK_NAME = "apexdex_notification_poll_once"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<NotificationPollWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(
                    PERIODIC_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
        }

        fun runOnce(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<NotificationPollWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(ONE_TIME_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }
    }
}

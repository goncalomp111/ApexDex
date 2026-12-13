package com.apexdex.app.data.repository

import com.apexdex.app.core.database.NotificationDao
import com.apexdex.app.core.network.ApexDexApiService
import com.apexdex.app.data.model.AppNotification
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

interface NotificationRepository {
    fun observeNotifications(userId: Int): Flow<List<AppNotification>>
    fun observeUnreadCount(userId: Int): Flow<Int>
    suspend fun refreshNotifications(userId: Int): Result<List<AppNotification>>
    suspend fun markAsRead(notificationId: Int): Result<AppNotification>
}

class DefaultNotificationRepository(
    private val api: ApexDexApiService,
    private val notificationDao: NotificationDao
) : NotificationRepository {

    override fun observeNotifications(userId: Int): Flow<List<AppNotification>> =
        notificationDao.observeByUser(userId).map { list -> list.map { it.toDomain() } }

    override fun observeUnreadCount(userId: Int): Flow<Int> =
        notificationDao.observeUnreadCount(userId)

    override suspend fun refreshNotifications(userId: Int): Result<List<AppNotification>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val response = api.getNotifications(userId)
                val entities = response.notifications.map { it.toEntity() }
                notificationDao.upsertAll(entities)
                entities.map { it.toDomain() }
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }

    override suspend fun markAsRead(notificationId: Int): Result<AppNotification> =
        withContext(Dispatchers.IO) {
            runCatching {
                val updated = api.markNotificationRead(notificationId).toEntity()
                notificationDao.upsert(updated)
                updated.toDomain()
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }
}

package com.apexdex.app.data.repository

import com.apexdex.app.core.network.ApexDexApiService
import com.apexdex.app.data.model.UserDashboard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface AnalyticsRepository {
    suspend fun getUserDashboard(userId: Int): Result<UserDashboard>
    suspend fun recordView(contentId: Int): Result<Int> = Result.success(0)
}

class DefaultAnalyticsRepository(
    private val api: ApexDexApiService
) : AnalyticsRepository {
    override suspend fun getUserDashboard(userId: Int): Result<UserDashboard> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.getUserDashboard(userId).toDomain()
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }

    override suspend fun recordView(contentId: Int): Result<Int> =
        withContext(Dispatchers.IO) {
            if (contentId <= 0) return@withContext Result.success(0)
            runCatching {
                api.recordView(contentId).viewsCount
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }
}

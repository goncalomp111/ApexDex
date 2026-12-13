package com.apexdex.app.fakes

import com.apexdex.app.data.model.UserDashboard
import com.apexdex.app.data.repository.AnalyticsRepository

class FakeAnalyticsRepository(
    var dashboardResult: Result<UserDashboard>
) : AnalyticsRepository {
    override suspend fun getUserDashboard(userId: Int): Result<UserDashboard> = dashboardResult
}

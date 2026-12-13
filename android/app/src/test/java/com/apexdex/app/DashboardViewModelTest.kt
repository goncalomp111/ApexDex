package com.apexdex.app

import com.apexdex.app.core.datastore.SessionState
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.UserDashboard
import com.apexdex.app.data.model.VehicleRarity
import com.apexdex.app.fakes.FakeAnalyticsRepository
import com.apexdex.app.fakes.FakeAuthRepository
import com.apexdex.app.fakes.FakeContentRepository
import com.apexdex.app.fakes.MainDispatcherRule
import com.apexdex.app.feature.dashboard.DashboardViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val cachedUserContents = listOf(
        ContentItem(
            id = 1,
            authorId = 1,
            authorUsername = "diogo_gt",
            title = "Serra da Estrela",
            description = "N339",
            category = ContentCategory.ROAD_TRIP,
            captureMode = "LIVE",
            imageUrl = null,
            latitude = null,
            longitude = null,
            locationName = "Torre",
            distanceKm = 42.6,
            avgSpeedKmh = 64.0,
            maxGForce = 0.94,
            roadSmoothness = 89.0,
            routePointsJson = null,
            vehicleMake = "Porsche",
            vehicleModel = "911 GT3",
            vehicleYear = 2023,
            rarity = VehicleRarity.EPIC,
            likesCount = 3,
            commentsCount = 2,
            ratingsCount = 3,
            avgRating = 4.67,
            viewsCount = 8,
            createdAt = "2026-12-04T10:00:00Z"
        ),
        ContentItem(
            id = 2,
            authorId = 1,
            authorUsername = "diogo_gt",
            title = "GT3 RS Cascais",
            description = "Boca do Inferno",
            category = ContentCategory.CAR_SPOTTING,
            captureMode = "LOCAL",
            imageUrl = null,
            latitude = null,
            longitude = null,
            locationName = "Cascais",
            distanceKm = 0.0,
            avgSpeedKmh = 0.0,
            maxGForce = 0.0,
            roadSmoothness = 0.0,
            routePointsJson = null,
            vehicleMake = "Porsche",
            vehicleModel = "911 GT3 RS",
            vehicleYear = 2024,
            rarity = VehicleRarity.LEGENDARY,
            likesCount = 2,
            commentsCount = 1,
            ratingsCount = 3,
            avgRating = 4.0,
            viewsCount = 6,
            createdAt = "2026-12-04T12:00:00Z"
        )
    )

    @Test
    fun `maps remote dashboard histogram 0 to 5 and pokedex counts accurately`() = runTest {
        val remoteDashboard = UserDashboard(
            userId = 1,
            totalContents = 2,
            totalViews = 14,
            totalComments = 3,
            totalLikes = 5,
            avgRating = 4.33,
            totalRatings = 6,
            ratingHistogram = mapOf(0 to 0, 1 to 0, 2 to 0, 3 to 1, 4 to 2, 5 to 3),
            totalDistanceKm = 42.6,
            pokedexByRarity = mapOf(
                VehicleRarity.COMMON to 0,
                VehicleRarity.RARE to 0,
                VehicleRarity.EPIC to 1,
                VehicleRarity.LEGENDARY to 1
            ),
            contentsByCategory = mapOf(
                ContentCategory.ROAD_TRIP to 1,
                ContentCategory.CAR_SPOTTING to 1,
                ContentCategory.MOTO_SPOTTING to 0,
                ContentCategory.SCENIC_SPOT to 0
            )
        )
        val vm = DashboardViewModel(
            requestedUserId = 1,
            analyticsRepository = FakeAnalyticsRepository(Result.success(remoteDashboard)),
            contentRepository = FakeContentRepository(initialContents = cachedUserContents),
            authRepository = FakeAuthRepository(SessionState(token = "jwt", userId = 1))
        )
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        val state = vm.uiState.value
        assertFalse(state.isLocalFallbackMode)
        assertEquals(14, state.totalViews)
        assertEquals(3, state.ratingHistogram[5])
        assertEquals(2, state.ratingHistogram[4])
        assertEquals(1, state.ratingHistogram[3])
        assertEquals(0, state.ratingHistogram[0])
        assertEquals(1, state.pokedexByRarity[VehicleRarity.EPIC])
        assertEquals(1, state.pokedexByRarity[VehicleRarity.LEGENDARY])

        collectJob.cancel()
    }

    @Test
    fun `graceful degradation computes local Room metrics when analytics service fails`() = runTest {
        val vm = DashboardViewModel(
            requestedUserId = 1,
            analyticsRepository = FakeAnalyticsRepository(
                Result.failure(IllegalStateException("503 Service Unavailable"))
            ),
            contentRepository = FakeContentRepository(initialContents = cachedUserContents),
            authRepository = FakeAuthRepository(SessionState(token = "jwt", userId = 1))
        )
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        val state = vm.uiState.value
        assertTrue(state.isLocalFallbackMode)
        assertTrue(state.fallbackNotice?.contains("modo local") == true)
        assertEquals(2, state.totalContents)
        assertEquals(14, state.totalViews)
        assertEquals(3, state.totalComments)
        assertEquals(42.6, state.totalDistanceKm, 0.01)
        assertEquals(1, state.pokedexByRarity[VehicleRarity.EPIC])
        assertEquals(1, state.pokedexByRarity[VehicleRarity.LEGENDARY])

        collectJob.cancel()
    }
}

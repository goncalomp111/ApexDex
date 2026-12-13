package com.apexdex.app

import com.apexdex.app.core.datastore.SessionState
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.SortOption
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.data.model.VehicleRarity
import com.apexdex.app.data.repository.UserRepository
import com.apexdex.app.fakes.FakeAuthRepository
import com.apexdex.app.fakes.FakeBatteryStatusProvider
import com.apexdex.app.fakes.FakeContentRepository
import com.apexdex.app.fakes.FakeNetworkStatusProvider
import com.apexdex.app.fakes.MainDispatcherRule
import com.apexdex.app.feature.feed.FeedTabMode
import com.apexdex.app.feature.feed.FeedViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeFollowingUserRepository(
        private val followingUsers: List<UserProfile>
    ) : UserRepository {
        override fun observeUser(userId: Int): Flow<UserProfile?> = flowOf(null)
        override fun searchCachedUsers(query: String): Flow<List<UserProfile>> = flowOf(followingUsers)
        override suspend fun refreshUserProfile(userId: Int): Result<UserProfile> = Result.failure(UnsupportedOperationException())
        override suspend fun refreshSearchUsers(query: String): Result<List<UserProfile>> = Result.success(followingUsers)
        override suspend fun toggleFollow(userId: Int, currentlyFollowing: Boolean): Result<Boolean> = Result.success(!currentlyFollowing)
        override suspend fun getFollowing(userId: Int): Result<List<UserProfile>> = Result.success(followingUsers)
    }

    private val sampleItems = listOf(
        ContentItem(
            id = 1,
            authorId = 1,
            authorUsername = "diogo_gt",
            title = "Serra da Estrela N339",
            description = "Road trip",
            category = ContentCategory.ROAD_TRIP,
            captureMode = "LIVE",
            imageUrl = null,
            latitude = 40.32,
            longitude = -7.61,
            locationName = "Serra da Estrela",
            distanceKm = 42.6,
            avgSpeedKmh = 64.0,
            maxGForce = 0.94,
            roadSmoothness = 89.0,
            routePointsJson = null,
            vehicleMake = "Porsche",
            vehicleModel = "911 GT3",
            vehicleYear = 2023,
            rarity = VehicleRarity.EPIC,
            likesCount = 5,
            commentsCount = 3,
            ratingsCount = 4,
            avgRating = 4.8,
            viewsCount = 20,
            createdAt = "2026-12-04T10:00:00Z"
        ),
        ContentItem(
            id = 2,
            authorId = 2,
            authorUsername = "sofia_riders",
            title = "Ducati Panigale V4 R",
            description = "Spotting Sintra",
            category = ContentCategory.MOTO_SPOTTING,
            captureMode = "LOCAL",
            imageUrl = null,
            latitude = 38.77,
            longitude = -9.41,
            locationName = "Sintra",
            distanceKm = 0.0,
            avgSpeedKmh = 0.0,
            maxGForce = 0.0,
            roadSmoothness = 0.0,
            routePointsJson = null,
            vehicleMake = "Ducati",
            vehicleModel = "Panigale V4 R",
            vehicleYear = 2023,
            rarity = VehicleRarity.RARE,
            likesCount = 1,
            commentsCount = 0,
            ratingsCount = 1,
            avgRating = 3.5,
            viewsCount = 5,
            createdAt = "2026-12-04T11:00:00Z"
        )
    )

    private val followedSofia = UserProfile(
        id = 2,
        username = "sofia_riders",
        email = null,
        fullName = "Sofia",
        bio = null,
        avatarUrl = null,
        interests = emptyList(),
        followersCount = 10,
        followingCount = 2,
        isFollowing = true
    )

    @Test
    fun `guest mode sorts by popularity and blocks For You tab`() = runTest {
        val contentRepo = FakeContentRepository(initialContents = sampleItems)
        val authRepo = FakeAuthRepository(SessionState(isGuestMode = true))
        val vm = FeedViewModel(
            contentRepository = contentRepo,
            authRepository = authRepo,
            notificationRepository = null,
            networkStatusProvider = FakeNetworkStatusProvider(),
            batteryStatusProvider = FakeBatteryStatusProvider()
        )

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        val initialState = vm.uiState.value
        assertTrue(initialState.isGuest)
        assertEquals(FeedTabMode.EXPLORE, initialState.activeTab)
        assertEquals(listOf(1, 2), initialState.items.map { it.id })

        vm.selectTab(FeedTabMode.FOR_YOU)
        assertEquals(FeedTabMode.EXPLORE, vm.uiState.value.activeTab)
        assertNotNull(vm.uiState.value.guestPromptMessage)

        collectJob.cancel()
    }

    @Test
    fun `registered user filters by category and sorts by rating or recent`() = runTest {
        val contentRepo = FakeContentRepository(initialContents = sampleItems)
        val authRepo = FakeAuthRepository(
            SessionState(token = "jwt", userId = 1, username = "diogo_gt", isGuestMode = false)
        )
        val userRepo = FakeFollowingUserRepository(listOf(followedSofia))
        val vm = FeedViewModel(
            contentRepository = contentRepo,
            authRepository = authRepo,
            notificationRepository = null,
            userRepository = userRepo,
            networkStatusProvider = FakeNetworkStatusProvider(),
            batteryStatusProvider = FakeBatteryStatusProvider()
        )

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        // Para Ti mostra apenas publicações dos utilizadores seguidos (Sofia -> id 2)
        assertEquals(FeedTabMode.FOR_YOU, vm.uiState.value.activeTab)
        assertTrue(vm.uiState.value.selectedCategories.isEmpty())
        assertEquals(listOf(2), vm.uiState.value.items.map { it.id })

        // Explorar mostra publicações de todos os utilizadores
        vm.selectTab(FeedTabMode.EXPLORE)
        vm.selectSortOption(SortOption.RATING)
        assertEquals(listOf(1, 2), vm.uiState.value.items.map { it.id })

        vm.selectCategory(ContentCategory.MOTO_SPOTTING)
        assertEquals(1, vm.uiState.value.items.size)
        assertEquals(2, vm.uiState.value.items.first().id)

        // Multi-seleção: adicionar ROAD_TRIP mostra ambas as categorias em simultâneo
        vm.toggleCategory(ContentCategory.ROAD_TRIP)
        assertEquals(setOf(ContentCategory.MOTO_SPOTTING, ContentCategory.ROAD_TRIP), vm.uiState.value.selectedCategories)
        assertEquals(2, vm.uiState.value.items.size)

        // Desmarcar ambos os chips volta automaticamente a mostrar todas as categorias
        vm.toggleCategory(ContentCategory.MOTO_SPOTTING)
        vm.toggleCategory(ContentCategory.ROAD_TRIP)
        assertTrue(vm.uiState.value.selectedCategories.isEmpty())
        assertEquals(2, vm.uiState.value.items.size)

        collectJob.cancel()
    }

    @Test
    fun `for you tab shows empty following prompt when following nobody and delete removes post`() = runTest {
        val contentRepo = FakeContentRepository(initialContents = sampleItems)
        val authRepo = FakeAuthRepository(
            SessionState(token = "jwt", userId = 1, username = "diogo_gt", isGuestMode = false)
        )
        val emptyFollowingRepo = FakeFollowingUserRepository(emptyList())
        val vm = FeedViewModel(
            contentRepository = contentRepo,
            authRepository = authRepo,
            notificationRepository = null,
            userRepository = emptyFollowingRepo,
            networkStatusProvider = FakeNetworkStatusProvider(),
            batteryStatusProvider = FakeBatteryStatusProvider()
        )
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        assertEquals(FeedTabMode.FOR_YOU, vm.uiState.value.activeTab)
        assertFalse(vm.uiState.value.isFollowingAnyone)
        assertTrue(vm.uiState.value.items.isEmpty())

        // Mudar para Explorar e apagar publicação 1 remove imediatamente da lista
        vm.selectTab(FeedTabMode.EXPLORE)
        assertEquals(2, vm.uiState.value.items.size)
        vm.deleteContent(1)
        assertEquals(listOf(2), vm.uiState.value.items.map { it.id })

        collectJob.cancel()
    }

    @Test
    fun `for you tab preselects profile interests and allows clearing or sorting`() = runTest {
        val contentRepo = FakeContentRepository(initialContents = sampleItems)
        val authRepo = FakeAuthRepository(
            SessionState(
                token = "jwt",
                userId = 1,
                username = "diogo_gt",
                interests = setOf("MOTO_SPOTTING"),
                isGuestMode = false
            )
        )
        val userRepo = FakeFollowingUserRepository(listOf(followedSofia))
        val vm = FeedViewModel(
            contentRepository = contentRepo,
            authRepository = authRepo,
            notificationRepository = null,
            userRepository = userRepo,
            networkStatusProvider = FakeNetworkStatusProvider(),
            batteryStatusProvider = FakeBatteryStatusProvider()
        )
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        assertEquals(FeedTabMode.FOR_YOU, vm.uiState.value.activeTab)
        assertEquals(setOf(ContentCategory.MOTO_SPOTTING), vm.uiState.value.selectedCategories)
        assertTrue(vm.uiState.value.isUsingFavoritePreset)
        assertEquals(listOf(2), vm.uiState.value.items.map { it.id })

        vm.toggleCategory(null)
        assertTrue(vm.uiState.value.selectedCategories.isEmpty())
        assertFalse(vm.uiState.value.isUsingFavoritePreset)

        vm.selectSortOption(SortOption.INTERACTIONS)
        assertEquals(SortOption.INTERACTIONS, vm.uiState.value.sortOption)

        collectJob.cancel()
    }
}

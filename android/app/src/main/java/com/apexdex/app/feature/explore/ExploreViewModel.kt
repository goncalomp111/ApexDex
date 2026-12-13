package com.apexdex.app.feature.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apexdex.app.core.device.BatteryStatusProvider
import com.apexdex.app.core.device.NetworkStatusProvider
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.SortOption
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.data.model.VehicleRarity
import com.apexdex.app.data.repository.ContentRepository
import com.apexdex.app.data.repository.UserRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ExploreSearchTab(val labelPt: String) {
    CONTENTS("Conteúdos"),
    USERS("Utilizadores")
}

enum class RoadSurfaceFilter(val labelPt: String) {
    ALL("Todos"),
    SMOOTH("Suave"),
    MODERATE("Moderado"),
    IRREGULAR("Irregular")
}

data class ExploreAdvancedFilters(
    // Rotas & Spots
    val minDistanceKm: Float = 0f,
    val maxDistanceKm: Float = 200f,
    val minAvgSpeedKmh: Float = 0f,
    val minPeakG: Float = 0f,
    val routeMinRating: Float = 0f,
    val surfaceType: RoadSurfaceFilter = RoadSurfaceFilter.ALL,
    val locationQuery: String = "",
    // Carros & Motas
    val selectedRarities: Set<VehicleRarity> = emptySet(),
    val vehicleMinRating: Float = 0f,
    val minYearText: String = ""
) {
    val hasRouteFiltersActive: Boolean
        get() = minDistanceKm > 0f ||
            maxDistanceKm < 200f ||
            minAvgSpeedKmh > 0f ||
            minPeakG > 0f ||
            routeMinRating > 0f ||
            surfaceType != RoadSurfaceFilter.ALL ||
            locationQuery.isNotBlank()

    val hasVehicleFiltersActive: Boolean
        get() = selectedRarities.isNotEmpty() ||
            vehicleMinRating > 0f ||
            minYearText.trim().toIntOrNull() != null

    val hasAnyActive: Boolean
        get() = hasRouteFiltersActive || hasVehicleFiltersActive

    fun hasActiveFiltersFor(category: ContentCategory): Boolean = when (category) {
        ContentCategory.ROAD_TRIP, ContentCategory.SCENIC_SPOT -> hasRouteFiltersActive
        ContentCategory.CAR_SPOTTING, ContentCategory.MOTO_SPOTTING -> hasVehicleFiltersActive
    }
}

data class ExploreUiState(
    val query: String = "",
    val activeTab: ExploreSearchTab = ExploreSearchTab.CONTENTS,
    val selectedCategories: Set<ContentCategory> = emptySet(),
    val advancedFilters: ExploreAdvancedFilters = ExploreAdvancedFilters(),
    val sortOption: SortOption = SortOption.RECENT,
    val contents: List<ContentItem> = emptyList(),
    val users: List<UserProfile> = emptyList(),
    val isLoading: Boolean = false,
    val isOffline: Boolean = false,
    val isLowBattery: Boolean = false,
    val batteryPercent: Int = 100,
    val degradedServices: List<String> = emptyList(),
    val errorMessage: String? = null
) {
    val selectedCategory: ContentCategory?
        get() = selectedCategories.singleOrNull()
}

private data class ExploreControlState(
    val query: String = "",
    val activeTab: ExploreSearchTab = ExploreSearchTab.CONTENTS,
    val selectedCategories: Set<ContentCategory> = emptySet(),
    val advancedFilters: ExploreAdvancedFilters = ExploreAdvancedFilters(),
    val sortOption: SortOption = SortOption.RECENT,
    val isLoading: Boolean = false,
    val degradedServices: List<String> = emptyList(),
    val errorMessage: String? = null
)

class ExploreViewModel(
    private val contentRepository: ContentRepository,
    private val userRepository: UserRepository,
    networkStatusProvider: NetworkStatusProvider,
    batteryStatusProvider: BatteryStatusProvider
) : ViewModel() {

    private val controls = MutableStateFlow(ExploreControlState())
    private var searchDebounceJob: Job? = null

    private val deviceFlow = combine(
        networkStatusProvider.networkStatus,
        batteryStatusProvider.batteryState
    ) { network, battery -> network to battery }

    val uiState: StateFlow<ExploreUiState> = combine(
        contentRepository.observeAllContents(),
        userRepository.searchCachedUsers(""),
        deviceFlow,
        controls
    ) { allContents, allUsers, (network, battery), ctrl ->
        val q = ctrl.query.trim().lowercase()
        val adv = ctrl.advancedFilters

        val filteredContents = allContents.filter { item ->
            val matchesCategory = ctrl.selectedCategories.isEmpty() || item.category in ctrl.selectedCategories
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.description.lowercase().contains(q) ||
                (item.locationName?.lowercase()?.contains(q) == true) ||
                (item.vehicleMake?.lowercase()?.contains(q) == true) ||
                (item.vehicleModel?.lowercase()?.contains(q) == true) ||
                item.authorUsername.lowercase().contains(q)

            matchesCategory && matchesQuery && matchesAdvancedFilters(item, adv)
        }.let { list ->
            when (ctrl.sortOption) {
                SortOption.RECENT -> list.sortedByDescending { it.id }
                SortOption.RATING -> list.sortedByDescending { it.avgRating }
                SortOption.VIEWS -> list.sortedByDescending { it.viewsCount }
                SortOption.INTERACTIONS -> list.sortedByDescending {
                    it.likesCount + it.commentsCount
                }
            }
        }

        val filteredUsers = allUsers.filter { user ->
            q.isEmpty() ||
                user.username.lowercase().contains(q) ||
                (user.fullName?.lowercase()?.contains(q) == true) ||
                (user.bio?.lowercase()?.contains(q) == true)
        }

        ExploreUiState(
            query = ctrl.query,
            activeTab = ctrl.activeTab,
            selectedCategories = ctrl.selectedCategories,
            advancedFilters = adv,
            sortOption = ctrl.sortOption,
            contents = filteredContents,
            users = filteredUsers,
            isLoading = ctrl.isLoading,
            isOffline = !network.isConnected,
            isLowBattery = battery.isLowBattery,
            batteryPercent = battery.levelPercent,
            degradedServices = ctrl.degradedServices,
            errorMessage = ctrl.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExploreUiState()
    )

    init {
        refreshAll()
    }

    fun onQueryChanged(query: String) {
        controls.update { it.copy(query = query) }
        searchDebounceJob?.cancel()
        searchDebounceJob = viewModelScope.launch {
            delay(300)
            refreshActiveTab()
        }
    }

    fun selectTab(tab: ExploreSearchTab) {
        controls.update { it.copy(activeTab = tab) }
        refreshActiveTab()
    }

    fun toggleCategory(category: ContentCategory?) {
        controls.update { ctrl ->
            val next = if (category == null) {
                emptySet()
            } else if (category in ctrl.selectedCategories) {
                ctrl.selectedCategories - category
            } else {
                ctrl.selectedCategories + category
            }
            ctrl.copy(selectedCategories = next)
        }
        refreshActiveTab()
    }

    fun selectCategory(category: ContentCategory?) = toggleCategory(category)

    fun applyAdvancedFilters(filters: ExploreAdvancedFilters) {
        controls.update { it.copy(advancedFilters = filters) }
    }

    fun clearAdvancedFilters() {
        controls.update { it.copy(advancedFilters = ExploreAdvancedFilters()) }
    }

    fun selectSortOption(option: SortOption) {
        controls.update { it.copy(sortOption = option) }
        refreshActiveTab()
    }

    fun refreshAll() {
        viewModelScope.launch {
            controls.update { it.copy(isLoading = true, errorMessage = null) }
            val cRes = contentRepository.refreshContents(
                category = controls.value.selectedCategories.singleOrNull(),
                query = controls.value.query,
                sortBy = controls.value.sortOption
            )
            val uRes = userRepository.refreshSearchUsers("")
            controls.update {
                it.copy(
                    isLoading = false,
                    degradedServices = cRes.getOrDefault(emptyList()),
                    errorMessage = cRes.exceptionOrNull()?.message ?: uRes.exceptionOrNull()?.message
                )
            }
        }
    }

    private fun refreshActiveTab() {
        viewModelScope.launch {
            controls.update { it.copy(isLoading = true, errorMessage = null) }
            val ctrl = controls.value
            if (ctrl.activeTab == ExploreSearchTab.CONTENTS) {
                val res = contentRepository.refreshContents(
                    category = ctrl.selectedCategories.singleOrNull(),
                    query = ctrl.query,
                    sortBy = ctrl.sortOption
                )
                controls.update {
                    it.copy(
                        isLoading = false,
                        degradedServices = res.getOrDefault(emptyList()),
                        errorMessage = res.exceptionOrNull()?.message
                    )
                }
            } else {
                val res = userRepository.refreshSearchUsers("")
                controls.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = res.exceptionOrNull()?.message
                    )
                }
            }
        }
    }

    private fun matchesAdvancedFilters(item: ContentItem, adv: ExploreAdvancedFilters): Boolean {
        if (!adv.hasAnyActive) return true

        val isRouteOrSpot = item.category == ContentCategory.ROAD_TRIP || item.category == ContentCategory.SCENIC_SPOT
        val isVehicle = item.category == ContentCategory.CAR_SPOTTING || item.category == ContentCategory.MOTO_SPOTTING

        if (isRouteOrSpot && adv.hasRouteFiltersActive) {
            if (adv.minDistanceKm > 0f && item.distanceKm < adv.minDistanceKm) return false
            if (adv.maxDistanceKm < 200f && item.distanceKm > adv.maxDistanceKm) return false
            if (adv.minAvgSpeedKmh > 0f && item.avgSpeedKmh < adv.minAvgSpeedKmh) return false
            if (adv.minPeakG > 0f && item.maxGForce < adv.minPeakG) return false
            if (adv.routeMinRating > 0f && item.avgRating < adv.routeMinRating) return false
            val locQ = adv.locationQuery.trim().lowercase()
            if (locQ.isNotEmpty()) {
                val hay = listOfNotNull(item.locationName, item.title, item.description).joinToString(" ").lowercase()
                if (!hay.contains(locQ)) return false
            }
            if (adv.surfaceType != RoadSurfaceFilter.ALL) {
                val desc = "${item.title} ${item.description}".lowercase()
                val matchesSurface = when (adv.surfaceType) {
                    RoadSurfaceFilter.ALL -> true
                    RoadSurfaceFilter.SMOOTH ->
                        item.roadSmoothness >= 80.0 || desc.contains("suave")
                    RoadSurfaceFilter.MODERATE ->
                        (item.roadSmoothness >= 50.0 && item.roadSmoothness < 80.0) || desc.contains("moderado")
                    RoadSurfaceFilter.IRREGULAR ->
                        (item.roadSmoothness > 0.0 && item.roadSmoothness < 50.0) || desc.contains("irregular")
                }
                if (!matchesSurface) return false
            }
        }

        if (isVehicle && adv.hasVehicleFiltersActive) {
            if (adv.selectedRarities.isNotEmpty() && (item.rarity == null || item.rarity !in adv.selectedRarities)) {
                return false
            }
            if (adv.vehicleMinRating > 0f && item.avgRating < adv.vehicleMinRating) return false
            val minYear = adv.minYearText.trim().toIntOrNull()
            if (minYear != null && (item.vehicleYear == null || item.vehicleYear < minYear)) return false
        }

        // Se o utilizador ativou apenas filtros de rota (ou apenas de veículo) sem selecionar categoria,
        // foca nos conteúdos compatíveis com os filtros ativos
        if (adv.hasRouteFiltersActive && !adv.hasVehicleFiltersActive && !isRouteOrSpot) return false
        if (adv.hasVehicleFiltersActive && !adv.hasRouteFiltersActive && !isVehicle) return false

        return true
    }
}

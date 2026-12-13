package com.apexdex.app.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apexdex.app.core.device.NetworkStatusProvider
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.UserDashboard
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.data.model.VehicleRarity
import com.apexdex.app.data.repository.AnalyticsRepository
import com.apexdex.app.data.repository.AuthRepository
import com.apexdex.app.data.repository.ContentRepository
import com.apexdex.app.data.repository.SocialRepository
import com.apexdex.app.data.repository.UserRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class DashboardUiState(
    val userId: Int? = null,
    val totalContents: Int = 0,
    val totalViews: Int = 0,
    val totalComments: Int = 0,
    val totalLikes: Int = 0,
    val avgRating: Double = 0.0,
    val totalRatings: Int = 0,
    val ratingHistogram: Map<Int, Int> = (0..5).associateWith { 0 },
    val totalDistanceKm: Double = 0.0,
    val pokedexByRarity: Map<VehicleRarity, Int> = VehicleRarity.entries.associateWith { 0 },
    val userContents: List<ContentItem> = emptyList(),
    val isLoading: Boolean = false,
    val isLocalFallbackMode: Boolean = false,
    val fallbackNotice: String? = null,
    val degradedServices: List<String> = emptyList(),
    val shareTargetItem: ContentItem? = null,
    val shareNoteInput: String = "",
    val availableShareUsers: List<UserProfile> = emptyList(),
    val isShareBusy: Boolean = false,
    val snackbarMessage: String? = null
)

private data class DashboardControls(
    val remoteDashboard: UserDashboard? = null,
    val isLoading: Boolean = false,
    val isLocalFallbackMode: Boolean = false,
    val fallbackNotice: String? = null,
    val shareTargetItem: ContentItem? = null,
    val shareNoteInput: String = "",
    val availableShareUsers: List<UserProfile> = emptyList(),
    val isShareBusy: Boolean = false,
    val snackbarMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    private val requestedUserId: Int?,
    private val analyticsRepository: AnalyticsRepository,
    private val contentRepository: ContentRepository,
    private val authRepository: AuthRepository,
    private val socialRepository: SocialRepository? = null,
    private val userRepository: UserRepository? = null,
    private val networkStatusProvider: NetworkStatusProvider? = null
) : ViewModel() {

    private val controls = MutableStateFlow(DashboardControls())

    private val userContentsFlow = authRepository.sessionFlow.flatMapLatest { session ->
        val uid = requestedUserId ?: session.userId
        if (uid == null) {
            flowOf(null to emptyList<ContentItem>())
        } else {
            contentRepository.observeUserContents(uid).flatMapLatest { list ->
                flowOf(uid to list)
            }
        }
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        userContentsFlow,
        controls
    ) { (uid, contents), ctrl ->
        val remote = ctrl.remoteDashboard
        if (remote != null && !ctrl.isLocalFallbackMode) {
            DashboardUiState(
                userId = uid,
                totalContents = remote.totalContents,
                totalViews = remote.totalViews,
                totalComments = remote.totalComments,
                totalLikes = remote.totalLikes,
                avgRating = remote.avgRating,
                totalRatings = remote.totalRatings,
                ratingHistogram = (0..5).associateWith { star -> remote.ratingHistogram[star] ?: 0 },
                totalDistanceKm = remote.totalDistanceKm,
                pokedexByRarity = VehicleRarity.entries.associateWith { r -> remote.pokedexByRarity[r] ?: 0 },
                userContents = contents,
                isLoading = ctrl.isLoading,
                isLocalFallbackMode = false,
                fallbackNotice = if (remote.degradedServices.isNotEmpty()) {
                    "Modo parcial (${remote.degradedServices.joinToString()})"
                } else {
                    null
                },
                degradedServices = remote.degradedServices,
                shareTargetItem = ctrl.shareTargetItem,
                shareNoteInput = ctrl.shareNoteInput,
                availableShareUsers = ctrl.availableShareUsers,
                isShareBusy = ctrl.isShareBusy,
                snackbarMessage = ctrl.snackbarMessage
            )
        } else {
            // Graceful Degradation: calcula métricas aproximadas a partir da cache Room local
            val totalViews = contents.sumOf { it.viewsCount }
            val totalComments = contents.sumOf { it.commentsCount }
            val totalLikes = contents.sumOf { it.likesCount }
            val totalRatings = contents.sumOf { it.ratingsCount }
            val weightedSum = contents.sumOf { it.avgRating * it.ratingsCount }
            val avgRating = if (totalRatings > 0) {
                (weightedSum / totalRatings)
            } else {
                val rated = contents.filter { it.avgRating > 0.0 }
                if (rated.isNotEmpty()) rated.map { it.avgRating }.average() else 0.0
            }
            val totalDistanceKm = contents.sumOf { it.distanceKm }
            val pokedex = VehicleRarity.entries.associateWith { rarity ->
                contents.count { it.rarity == rarity }
            }
            val localHistogram = (0..5).associateWith { 0 }.toMutableMap()
            contents.forEach { item ->
                if (item.ratingsCount > 0) {
                    val bucket = item.avgRating.roundToInt().coerceIn(0, 5)
                    localHistogram[bucket] = (localHistogram[bucket] ?: 0) + item.ratingsCount
                }
            }

            DashboardUiState(
                userId = uid,
                totalContents = contents.size,
                totalViews = totalViews,
                totalComments = totalComments,
                totalLikes = totalLikes,
                avgRating = avgRating,
                totalRatings = totalRatings,
                ratingHistogram = localHistogram,
                totalDistanceKm = totalDistanceKm,
                pokedexByRarity = pokedex,
                userContents = contents,
                isLoading = ctrl.isLoading,
                isLocalFallbackMode = ctrl.isLocalFallbackMode,
                fallbackNotice = ctrl.fallbackNotice,
                shareTargetItem = ctrl.shareTargetItem,
                shareNoteInput = ctrl.shareNoteInput,
                availableShareUsers = ctrl.availableShareUsers,
                isShareBusy = ctrl.isShareBusy,
                snackbarMessage = ctrl.snackbarMessage
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(userId = requestedUserId, isLoading = true)
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val uid = requestedUserId ?: authRepository.sessionFlow.first().userId ?: return@launch
            controls.update { it.copy(isLoading = true) }
            // Atualiza conteúdos em cache para o histórico e eventual fallback local
            contentRepository.refreshContents(userId = uid)
            val result = analyticsRepository.getUserDashboard(uid)
            result.fold(
                onSuccess = { dashboard ->
                    controls.update {
                        it.copy(
                            remoteDashboard = dashboard,
                            isLoading = false,
                            isLocalFallbackMode = false,
                            fallbackNotice = null
                        )
                    }
                },
                onFailure = {
                    val isOffline = networkStatusProvider?.networkStatus?.value?.isConnected == false
                    controls.update {
                        it.copy(
                            remoteDashboard = null,
                            isLoading = false,
                            isLocalFallbackMode = true,
                            fallbackNotice = if (isOffline) {
                                "Modo offline · A mostrar estatísticas em modo local"
                            } else {
                                "A mostrar estatísticas em modo local guardadas no telemóvel"
                            }
                        )
                    }
                }
            )
        }
    }

    fun openShareSheet(item: ContentItem) {
        viewModelScope.launch {
            val session = authRepository.sessionFlow.first()
            if (!session.isLoggedIn) {
                controls.update {
                    it.copy(snackbarMessage = "Inicia sessão para enviar conteúdos por mensagem.")
                }
                return@launch
            }
            controls.update { it.copy(shareTargetItem = item, shareNoteInput = "") }
            searchShareUsers("")
        }
    }

    fun closeShareSheet() {
        controls.update { it.copy(shareTargetItem = null, shareNoteInput = "", isShareBusy = false) }
    }

    fun onShareNoteChanged(value: String) {
        controls.update { it.copy(shareNoteInput = value) }
    }

    fun searchShareUsers(query: String) {
        val repo = userRepository ?: return
        viewModelScope.launch {
            val myId = authRepository.sessionFlow.first().userId
            val users = repo.refreshSearchUsers(query).getOrDefault(emptyList())
                .filter { it.id != myId }
            controls.update { it.copy(availableShareUsers = users) }
        }
    }

    fun sendShareToUser(targetUser: UserProfile) {
        val item = controls.value.shareTargetItem ?: return
        val repo = socialRepository ?: return
        viewModelScope.launch {
            controls.update { it.copy(isShareBusy = true) }
            val note = controls.value.shareNoteInput.trim().ifBlank {
                "Olha esta publicação no ApexDex: ${item.title}"
            }
            val result = repo.shareMessage(
                recipientId = targetUser.id,
                contentId = item.id,
                message = note
            )
            result.fold(
                onSuccess = {
                    controls.update {
                        it.copy(
                            shareTargetItem = null,
                            shareNoteInput = "",
                            isShareBusy = false,
                            snackbarMessage = "Enviado para @${targetUser.username}"
                        )
                    }
                },
                onFailure = { err ->
                    controls.update {
                        it.copy(
                            isShareBusy = false,
                            snackbarMessage = err.message ?: "Não foi possível enviar a mensagem."
                        )
                    }
                }
            )
        }
    }

    fun clearSnackbar() {
        controls.update { it.copy(snackbarMessage = null) }
    }
}

package com.apexdex.app.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apexdex.app.core.datastore.ThemeMode
import com.apexdex.app.core.device.DeviceAdaptationProfile
import com.apexdex.app.core.device.DeviceAdaptationProvider
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.GarageCollection
import com.apexdex.app.data.model.LocalDraft
import com.apexdex.app.data.model.UserDashboard
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.data.model.VehicleRarity
import com.apexdex.app.data.repository.AnalyticsRepository
import com.apexdex.app.data.repository.AuthRepository
import com.apexdex.app.data.repository.ContentRepository
import com.apexdex.app.data.repository.NotificationRepository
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

enum class ProfileSectionTab(val labelPt: String) {
    POSTS("Publicações"),
    DRAFTS("Rascunhos")
}

data class ProfileUiState(
    val targetUserId: Int? = null,
    val isGuestViewer: Boolean = false,
    val isOwnProfile: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val profile: UserProfile? = null,
    val contents: List<ContentItem> = emptyList(),
    val totalPostsCount: Int = 0,
    val selectedCategories: Set<ContentCategory> = emptySet(),
    val drafts: List<LocalDraft> = emptyList(),
    val activeSectionTab: ProfileSectionTab = ProfileSectionTab.POSTS,
    val collections: List<GarageCollection> = emptyList(),
    val collectionCoverUrls: Map<Int, String?> = emptyMap(),
    val unreadNotificationsCount: Int = 0,
    val dashboard: UserDashboard? = null,
    val isDashboardLocalFallback: Boolean = false,
    val ecoBannerMessage: String? = null,
    val isUploadingCover: Boolean = false,
    val showEditProfileSheet: Boolean = false,
    val editFullNameInput: String = "",
    val editBioInput: String = "",
    val editSelectedInterests: Set<ContentCategory> = emptySet(),
    val isSavingProfile: Boolean = false,
    val followListTitle: String? = null,
    val followListUsers: List<UserProfile> = emptyList(),
    val isLoadingFollowList: Boolean = false,
    val shareTargetItem: ContentItem? = null,
    val shareNoteInput: String = "",
    val availableShareUsers: List<UserProfile> = emptyList(),
    val isShareBusy: Boolean = false,
    val snackbarMessage: String? = null,
    val isLoading: Boolean = false,
    val isFollowActionPending: Boolean = false,
    val guestPromptMessage: String? = null,
    val errorMessage: String? = null
)

private data class ProfileControls(
    val activeSectionTab: ProfileSectionTab = ProfileSectionTab.POSTS,
    val selectedCategories: Set<ContentCategory> = emptySet(),
    val remoteDashboard: UserDashboard? = null,
    val isDashboardLocalFallback: Boolean = false,
    val isUploadingCover: Boolean = false,
    val showEditProfileSheet: Boolean = false,
    val editFullNameInput: String = "",
    val editBioInput: String = "",
    val editSelectedInterests: Set<ContentCategory> = emptySet(),
    val isSavingProfile: Boolean = false,
    val followListTitle: String? = null,
    val followListUsers: List<UserProfile> = emptyList(),
    val isLoadingFollowList: Boolean = false,
    val shareTargetItem: ContentItem? = null,
    val shareNoteInput: String = "",
    val availableShareUsers: List<UserProfile> = emptyList(),
    val isShareBusy: Boolean = false,
    val snackbarMessage: String? = null,
    val isLoading: Boolean = false,
    val isFollowActionPending: Boolean = false,
    val guestPromptMessage: String? = null,
    val errorMessage: String? = null
)

private data class ProfileBundle(
    val user: UserProfile? = null,
    val contents: List<ContentItem> = emptyList(),
    val collections: List<GarageCollection> = emptyList(),
    val collectionCoverUrls: Map<Int, String?> = emptyMap(),
    val unreadNotificationsCount: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(
    private val requestedUserId: Int?,
    private val userRepository: UserRepository,
    private val contentRepository: ContentRepository,
    private val socialRepository: SocialRepository,
    private val authRepository: AuthRepository,
    private val notificationRepository: NotificationRepository? = null,
    private val deviceAdaptationProvider: DeviceAdaptationProvider? = null,
    private val analyticsRepository: AnalyticsRepository? = null
) : ViewModel() {

    private val controls = MutableStateFlow(ProfileControls())

    private val effectiveUserIdFlow = authRepository.sessionFlow.flatMapLatest { session ->
        val resolvedId = requestedUserId ?: session.userId
        flowOf(Pair(session, resolvedId))
    }

    private val profileDataFlow = effectiveUserIdFlow.flatMapLatest { (session, resolvedId) ->
        if (resolvedId == null) {
            flowOf(Pair(session, ProfileBundle()))
        } else {
            val unreadFlow = if (session.userId == resolvedId && notificationRepository != null) {
                notificationRepository.observeUnreadCount(resolvedId)
            } else {
                flowOf(0)
            }
            combine(
                userRepository.observeUser(resolvedId),
                contentRepository.observeUserContents(resolvedId),
                socialRepository.observeUserCollections(resolvedId),
                contentRepository.observeAllContents(),
                unreadFlow
            ) { user, contents, collections, allContents, unread ->
                val byId = allContents.associateBy { it.id }
                val covers = collections.associate { col ->
                    col.id to col.contentIds.firstNotNullOfOrNull { cid ->
                        byId[cid]?.allImageUrls?.firstOrNull()
                    }
                }
                Pair(session, ProfileBundle(user, contents, collections, covers, unread))
            }
        }
    }

    private val adaptationFlow = deviceAdaptationProvider?.profile ?: flowOf(DeviceAdaptationProfile())

    val uiState: StateFlow<ProfileUiState> = combine(
        profileDataFlow,
        contentRepository.observeDrafts(),
        adaptationFlow,
        controls
    ) { (session, bundle), drafts, adaptation, ctrl ->
        val resolvedId = requestedUserId ?: session.userId
        val isOwn = resolvedId != null && session.userId == resolvedId
        val filteredContents = if (ctrl.selectedCategories.isEmpty()) {
            bundle.contents
        } else {
            bundle.contents.filter { it.category in ctrl.selectedCategories }
        }
        val effectiveDashboard = if (ctrl.remoteDashboard != null && !ctrl.isDashboardLocalFallback) {
            ctrl.remoteDashboard
        } else if (resolvedId != null) {
            buildLocalFallbackDashboard(resolvedId, bundle.contents)
        } else {
            null
        }
        ProfileUiState(
            targetUserId = resolvedId,
            isGuestViewer = !session.isLoggedIn,
            isOwnProfile = isOwn,
            themeMode = session.themeMode,
            profile = bundle.user,
            contents = filteredContents,
            totalPostsCount = bundle.contents.size,
            selectedCategories = ctrl.selectedCategories,
            drafts = if (isOwn) drafts else emptyList(),
            activeSectionTab = if (isOwn) ctrl.activeSectionTab else ProfileSectionTab.POSTS,
            collections = bundle.collections,
            collectionCoverUrls = bundle.collectionCoverUrls,
            unreadNotificationsCount = bundle.unreadNotificationsCount,
            dashboard = effectiveDashboard,
            isDashboardLocalFallback = ctrl.isDashboardLocalFallback,
            ecoBannerMessage = adaptation.ecoBannerMessage,
            isUploadingCover = ctrl.isUploadingCover,
            showEditProfileSheet = ctrl.showEditProfileSheet,
            editFullNameInput = ctrl.editFullNameInput,
            editBioInput = ctrl.editBioInput,
            editSelectedInterests = ctrl.editSelectedInterests,
            isSavingProfile = ctrl.isSavingProfile,
            followListTitle = ctrl.followListTitle,
            followListUsers = ctrl.followListUsers,
            isLoadingFollowList = ctrl.isLoadingFollowList,
            shareTargetItem = ctrl.shareTargetItem,
            shareNoteInput = ctrl.shareNoteInput,
            availableShareUsers = ctrl.availableShareUsers.filter { it.id != session.userId },
            isShareBusy = ctrl.isShareBusy,
            snackbarMessage = ctrl.snackbarMessage,
            isLoading = ctrl.isLoading,
            isFollowActionPending = ctrl.isFollowActionPending,
            guestPromptMessage = ctrl.guestPromptMessage,
            errorMessage = ctrl.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState(targetUserId = requestedUserId)
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val targetId = requestedUserId ?: authRepository.sessionFlow.first().userId ?: return@launch
            loadRemoteProfile(targetId)
        }
    }

    private suspend fun loadRemoteProfile(userId: Int) {
        controls.update { it.copy(isLoading = true, errorMessage = null) }
        val uRes = userRepository.refreshUserProfile(userId)
        val cRes = contentRepository.refreshContents(userId = userId)
        socialRepository.refreshUserCollections(userId)
        notificationRepository?.refreshNotifications(userId)
        val dRes = analyticsRepository?.getUserDashboard(userId)
        controls.update { ctrl ->
            val remoteDash = dRes?.getOrNull()
            val dashFailed = dRes != null && dRes.isFailure
            ctrl.copy(
                isLoading = false,
                remoteDashboard = remoteDash ?: ctrl.remoteDashboard,
                isDashboardLocalFallback = dashFailed,
                errorMessage = uRes.exceptionOrNull()?.message ?: cRes.exceptionOrNull()?.message
            )
        }
    }

    private fun buildLocalFallbackDashboard(
        userId: Int,
        contents: List<ContentItem>
    ): UserDashboard {
        val totalViews = contents.sumOf { it.viewsCount }
        val totalComments = contents.sumOf { it.commentsCount }
        val totalLikes = contents.sumOf { it.likesCount }
        val totalRatings = contents.sumOf { it.ratingsCount }
        val weightedSum = contents.sumOf { it.avgRating * it.ratingsCount }
        val avgRating = if (totalRatings > 0) {
            weightedSum / totalRatings
        } else {
            val rated = contents.filter { it.avgRating > 0.0 }
            if (rated.isNotEmpty()) rated.map { it.avgRating }.average() else 0.0
        }
        val histogram = (0..5).associateWith { 0 }.toMutableMap()
        contents.forEach { item ->
            if (item.ratingsCount > 0) {
                val bucket = item.avgRating.roundToInt().coerceIn(1, 5)
                histogram[bucket] = (histogram[bucket] ?: 0) + item.ratingsCount
            }
        }
        return UserDashboard(
            userId = userId,
            totalContents = contents.size,
            totalViews = totalViews,
            totalComments = totalComments,
            totalLikes = totalLikes,
            avgRating = avgRating,
            totalRatings = totalRatings,
            ratingHistogram = histogram,
            totalDistanceKm = contents.sumOf { it.distanceKm },
            pokedexByRarity = VehicleRarity.entries.associateWith { r -> contents.count { it.rarity == r } },
            contentsByCategory = ContentCategory.entries.associateWith { c -> contents.count { it.category == c } }
        )
    }

    fun selectSectionTab(tab: ProfileSectionTab) {
        controls.update { it.copy(activeSectionTab = tab) }
    }

    fun toggleCategoryFilter(category: ContentCategory?) {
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
    }

    fun uploadCoverImage(localFilePath: String) {
        viewModelScope.launch {
            controls.update { it.copy(isUploadingCover = true, errorMessage = null) }
            val res = userRepository.uploadCoverImage(localFilePath)
            controls.update {
                it.copy(
                    isUploadingCover = false,
                    snackbarMessage = if (res.isSuccess) {
                        "Imagem de capa atualizada!"
                    } else {
                        res.exceptionOrNull()?.message ?: "Erro ao atualizar imagem de capa."
                    }
                )
            }
        }
    }

    fun deleteDraft(localId: Long) {
        viewModelScope.launch {
            contentRepository.deleteDraft(localId)
        }
    }

    fun openEditProfileSheet() {
        val current = uiState.value.profile ?: return
        val selectedCats = current.interests
            .map { ContentCategory.fromApi(it) }
            .toSet()
        controls.update {
            it.copy(
                showEditProfileSheet = true,
                editFullNameInput = current.fullName.orEmpty(),
                editBioInput = current.bio.orEmpty(),
                editSelectedInterests = selectedCats
            )
        }
    }

    fun closeEditProfileSheet() {
        controls.update { it.copy(showEditProfileSheet = false) }
    }

    fun onEditFullNameChanged(value: String) {
        controls.update { it.copy(editFullNameInput = value) }
    }

    fun onEditBioChanged(value: String) {
        controls.update { it.copy(editBioInput = value) }
    }

    fun toggleEditInterest(category: ContentCategory) {
        controls.update { ctrl ->
            val updated = if (category in ctrl.editSelectedInterests) {
                ctrl.editSelectedInterests - category
            } else {
                ctrl.editSelectedInterests + category
            }
            ctrl.copy(editSelectedInterests = updated)
        }
    }

    fun saveEditedProfile() {
        val ctrl = controls.value
        viewModelScope.launch {
            controls.update { it.copy(isSavingProfile = true, errorMessage = null) }
            val res = userRepository.updateMyProfile(
                fullName = ctrl.editFullNameInput,
                bio = ctrl.editBioInput,
                interests = ctrl.editSelectedInterests.map { it.apiValue }
            )
            controls.update {
                it.copy(
                    isSavingProfile = false,
                    showEditProfileSheet = if (res.isSuccess) false else it.showEditProfileSheet,
                    snackbarMessage = if (res.isSuccess) {
                        "Perfil e interesses atualizados!"
                    } else {
                        res.exceptionOrNull()?.message ?: "Erro ao atualizar perfil."
                    }
                )
            }
        }
    }

    fun openFollowersSheet() {
        val uid = uiState.value.targetUserId ?: return
        controls.update {
            it.copy(
                followListTitle = "Seguidores",
                followListUsers = emptyList(),
                isLoadingFollowList = true
            )
        }
        viewModelScope.launch {
            val res = userRepository.getFollowers(uid)
            controls.update {
                it.copy(
                    isLoadingFollowList = false,
                    followListUsers = res.getOrDefault(emptyList())
                )
            }
        }
    }

    fun openFollowingSheet() {
        val uid = uiState.value.targetUserId ?: return
        controls.update {
            it.copy(
                followListTitle = "A Seguir",
                followListUsers = emptyList(),
                isLoadingFollowList = true
            )
        }
        viewModelScope.launch {
            val res = userRepository.getFollowing(uid)
            controls.update {
                it.copy(
                    isLoadingFollowList = false,
                    followListUsers = res.getOrDefault(emptyList())
                )
            }
        }
    }

    fun closeFollowListSheet() {
        controls.update { it.copy(followListTitle = null, followListUsers = emptyList()) }
    }

    fun openShareSheet(item: ContentItem) {
        if (uiState.value.isGuestViewer) {
            controls.update {
                it.copy(guestPromptMessage = "Inicia sessão ou cria conta para enviar publicações por mensagem.")
            }
            return
        }
        controls.update { it.copy(shareTargetItem = item, shareNoteInput = "") }
        viewModelScope.launch {
            val users = userRepository.refreshSearchUsers("").getOrNull() ?: emptyList()
            controls.update { it.copy(availableShareUsers = users) }
        }
    }

    fun searchShareUsers(query: String) {
        viewModelScope.launch {
            val users = userRepository.refreshSearchUsers(query).getOrNull() ?: return@launch
            controls.update { it.copy(availableShareUsers = users) }
        }
    }

    fun onShareNoteChanged(note: String) {
        controls.update { it.copy(shareNoteInput = note) }
    }

    fun closeShareSheet() {
        controls.update { it.copy(shareTargetItem = null, shareNoteInput = "") }
    }

    fun sendShareToUser(recipient: UserProfile) {
        val target = controls.value.shareTargetItem ?: return
        val note = controls.value.shareNoteInput.trim().ifEmpty {
            "Vê esta publicação no ApexDex: ${target.title}"
        }
        viewModelScope.launch {
            controls.update { it.copy(isShareBusy = true) }
            val res = socialRepository.shareMessage(
                recipientId = recipient.id,
                contentId = target.id,
                message = note
            )
            controls.update {
                it.copy(
                    isShareBusy = false,
                    shareTargetItem = null,
                    shareNoteInput = "",
                    snackbarMessage = if (res.isSuccess) {
                        "Publicação enviada a @${recipient.username}!"
                    } else {
                        res.exceptionOrNull()?.message ?: "Erro ao enviar publicação."
                    }
                )
            }
        }
    }

    fun clearSnackbar() {
        controls.update { it.copy(snackbarMessage = null) }
    }

    fun toggleFollow() {
        val current = uiState.value
        val profile = current.profile ?: return
        if (current.isGuestViewer) {
            controls.update {
                it.copy(guestPromptMessage = "Inicia sessão ou cria conta para seguir @${profile.username}.")
            }
            return
        }
        if (current.isOwnProfile || current.isFollowActionPending) return

        val currentlyFollowing = profile.isFollowing == true
        viewModelScope.launch {
            controls.update { it.copy(isFollowActionPending = true, errorMessage = null) }
            val result = userRepository.toggleFollow(profile.id, currentlyFollowing)
            controls.update {
                it.copy(
                    isFollowActionPending = false,
                    errorMessage = result.exceptionOrNull()?.message
                )
            }
        }
    }

    fun dismissGuestPrompt() {
        controls.update { it.copy(guestPromptMessage = null) }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            authRepository.toggleTheme()
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }
}

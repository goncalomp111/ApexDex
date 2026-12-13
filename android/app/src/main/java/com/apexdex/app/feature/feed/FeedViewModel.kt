package com.apexdex.app.feature.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apexdex.app.core.datastore.ThemeMode
import com.apexdex.app.core.device.BatteryStatusProvider
import com.apexdex.app.core.device.NetworkStatusProvider
import com.apexdex.app.data.model.CommentItem
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.GarageCollection
import com.apexdex.app.data.model.SortOption
import com.apexdex.app.data.model.UserProfile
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FeedTabMode(val labelPt: String) {
    FOR_YOU("Para Ti"),
    EXPLORE("Explorar")
}

data class FeedUiState(
    val isGuest: Boolean = true,
    val currentUserId: Int? = null,
    val username: String? = null,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val activeTab: FeedTabMode = FeedTabMode.EXPLORE,
    val selectedCategories: Set<ContentCategory> = emptySet(),
    val isUsingFavoritePreset: Boolean = false,
    val sortOption: SortOption = SortOption.RECENT,
    val items: List<ContentItem> = emptyList(),
    val isFollowingAnyone: Boolean = true,
    val likedContentIds: Set<Int> = emptySet(),
    val bookmarkedContentIds: Set<Int> = emptySet(),
    val pendingUploadsCount: Int = 0,
    val isSyncingPending: Boolean = false,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val isLowBattery: Boolean = false,
    val batteryPercent: Int = 100,
    val degradedServices: List<String> = emptyList(),
    val unreadNotificationsCount: Int = 0,
    val guestPromptMessage: String? = null,
    val errorMessage: String? = null,
    val shareTargetItem: ContentItem? = null,
    val shareNoteInput: String = "",
    val availableUsers: List<UserProfile> = emptyList(),
    val isShareBusy: Boolean = false,
    val commentsTargetItem: ContentItem? = null,
    val commentsList: List<CommentItem> = emptyList(),
    val isLoadingComments: Boolean = false,
    val commentInput: String = "",
    val isSubmittingComment: Boolean = false,
    val bookmarkTargetItem: ContentItem? = null,
    val userCollections: List<GarageCollection> = emptyList(),
    val newCollectionName: String = "",
    val isCollectionBusy: Boolean = false,
    val snackbarMessage: String? = null
) {
    val selectedCategory: ContentCategory?
        get() = selectedCategories.singleOrNull()
}

private data class FeedControlState(
    val activeTab: FeedTabMode = FeedTabMode.FOR_YOU,
    val selectedCategories: Set<ContentCategory> = emptySet(),
    val hasEditedForYouCategories: Boolean = false,
    val sortOption: SortOption = SortOption.RECENT,
    val hasManualSort: Boolean = false,
    val followingUserIds: Set<Int> = emptySet(),
    val hasLoadedFollowing: Boolean = false,
    val isRefreshing: Boolean = false,
    val isSyncingPending: Boolean = false,
    val degradedServices: List<String> = emptyList(),
    val guestPromptMessage: String? = null,
    val errorMessage: String? = null,
    val likedContentIds: Set<Int> = emptySet(),
    val likeCountOverrides: Map<Int, Int> = emptyMap(),
    val shareTargetItem: ContentItem? = null,
    val shareNoteInput: String = "",
    val availableUsers: List<UserProfile> = emptyList(),
    val isShareBusy: Boolean = false,
    val commentsTargetItem: ContentItem? = null,
    val commentsList: List<CommentItem> = emptyList(),
    val isLoadingComments: Boolean = false,
    val commentInput: String = "",
    val isSubmittingComment: Boolean = false,
    val bookmarkTargetItem: ContentItem? = null,
    val newCollectionName: String = "",
    val isCollectionBusy: Boolean = false,
    val snackbarMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModel(
    private val contentRepository: ContentRepository,
    private val authRepository: AuthRepository,
    private val notificationRepository: NotificationRepository? = null,
    private val socialRepository: SocialRepository? = null,
    private val userRepository: UserRepository? = null,
    private val networkStatusProvider: NetworkStatusProvider,
    batteryStatusProvider: BatteryStatusProvider
) : ViewModel() {

    private val controls = MutableStateFlow(FeedControlState())
    private var lastInterests: Set<String> = emptySet()
    private val hydratedLikeIds = mutableSetOf<Int>()

    private val pendingTotalFlow = combine(
        contentRepository.observePendingUploadsCount(),
        socialRepository?.observePendingSocialActionsCount() ?: flowOf(0)
    ) { uploads, social -> uploads + social }

    private val deviceFlow = combine(
        networkStatusProvider.networkStatus,
        batteryStatusProvider.batteryState,
        pendingTotalFlow
    ) { network, battery, pendingCount -> Triple(network, battery, pendingCount) }

    private val userAuxFlow = authRepository.sessionFlow.flatMapLatest { session ->
        val uid = session.userId
        val unreadFlow = if (uid == null || notificationRepository == null) {
            flowOf(0)
        } else {
            notificationRepository.observeUnreadCount(uid)
        }
        val collectionsFlow = if (uid == null || socialRepository == null) {
            flowOf(emptyList())
        } else {
            socialRepository.observeUserCollections(uid)
        }
        combine(unreadFlow, collectionsFlow) { unread, cols -> unread to cols }
    }

    private val cachedContentFlow = combine(
        contentRepository.observeAllContents(),
        contentRepository.observePersonalizedFeed()
    ) { all, personalized -> all to personalized }

    val uiState: StateFlow<FeedUiState> = combine(
        authRepository.sessionFlow,
        cachedContentFlow,
        deviceFlow,
        userAuxFlow,
        controls
    ) { session, (allItems, personalizedItems), (network, battery, pendingCount), (unreadCount, collections), ctrl ->
        val isGuest = !session.isLoggedIn
        lastInterests = session.interests

        val profileInterestCategories = session.interests.mapNotNull { raw ->
            ContentCategory.entries.firstOrNull { it.apiValue.equals(raw.trim(), ignoreCase = true) }
        }.toSet()

        val effectiveTab = if (isGuest) FeedTabMode.EXPLORE else ctrl.activeTab

        val baseList = if (!isGuest && effectiveTab == FeedTabMode.FOR_YOU) {
            // "Para Ti": mostra exclusivamente publicações dos utilizadores que eu sigo
            allItems.filter { it.authorId in ctrl.followingUserIds }
        } else {
            allItems
        }

        // Categorias favoritas do utilizador: primeiro interesses do perfil, depois categorias de interações/posts que existam no feed seguido
        val inferredInteractionCategories = if (profileInterestCategories.isEmpty() && session.userId != null) {
            val followedCategories = baseList.map { it.category }.toSet()
            val likedCats = allItems
                .filter { it.id in ctrl.likedContentIds }
                .map { it.category }
            val ownCats = allItems
                .filter { it.authorId == session.userId }
                .map { it.category }
            (likedCats + ownCats)
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .map { it.key }
                .filter { it in followedCategories }
                .take(2)
                .toSet()
        } else {
            emptySet()
        }
        val favoriteCategories = profileInterestCategories.ifEmpty { inferredInteractionCategories }
        val usingFavoritePreset = !isGuest &&
            effectiveTab == FeedTabMode.FOR_YOU &&
            !ctrl.hasEditedForYouCategories &&
            favoriteCategories.isNotEmpty()
        val effectiveSelectedCategories = if (usingFavoritePreset) {
            favoriteCategories
        } else {
            ctrl.selectedCategories
        }

        val withOverrides = baseList.map { item ->
            val overrideCount = ctrl.likeCountOverrides[item.id]
            if (overrideCount != null) item.copy(likesCount = overrideCount) else item
        }

        val filtered = withOverrides.filter { item ->
            effectiveSelectedCategories.isEmpty() || item.category in effectiveSelectedCategories
        }

        val sorted = if (isGuest && !ctrl.hasManualSort) {
            filtered.sortedByDescending { item ->
                item.avgRating * 10.0 + item.viewsCount + item.likesCount + item.commentsCount + item.ratingsCount
            }
        } else {
            when (ctrl.sortOption) {
                SortOption.RECENT -> filtered.sortedByDescending { it.id }
                SortOption.RATING -> filtered.sortedByDescending { it.avgRating }
                SortOption.VIEWS -> filtered.sortedByDescending { it.viewsCount }
                SortOption.INTERACTIONS -> filtered.sortedByDescending {
                    it.likesCount + it.commentsCount
                }
            }
        }

        val bookmarkedIds = collections.flatMap { it.contentIds }.toSet()

        FeedUiState(
            isGuest = isGuest,
            currentUserId = session.userId,
            username = session.username,
            themeMode = session.themeMode,
            activeTab = effectiveTab,
            selectedCategories = effectiveSelectedCategories,
            isUsingFavoritePreset = usingFavoritePreset,
            sortOption = ctrl.sortOption,
            items = sorted,
            isFollowingAnyone = !ctrl.hasLoadedFollowing || ctrl.followingUserIds.isNotEmpty(),
            likedContentIds = ctrl.likedContentIds,
            bookmarkedContentIds = bookmarkedIds,
            pendingUploadsCount = pendingCount,
            isSyncingPending = ctrl.isSyncingPending,
            isRefreshing = ctrl.isRefreshing,
            isOffline = !network.isConnected,
            isLowBattery = battery.isLowBattery,
            batteryPercent = battery.levelPercent,
            degradedServices = ctrl.degradedServices,
            unreadNotificationsCount = unreadCount,
            guestPromptMessage = ctrl.guestPromptMessage,
            errorMessage = ctrl.errorMessage,
            shareTargetItem = ctrl.shareTargetItem,
            shareNoteInput = ctrl.shareNoteInput,
            availableUsers = ctrl.availableUsers.filter { it.id != session.userId },
            isShareBusy = ctrl.isShareBusy,
            commentsTargetItem = ctrl.commentsTargetItem,
            commentsList = ctrl.commentsList,
            isLoadingComments = ctrl.isLoadingComments,
            commentInput = ctrl.commentInput,
            isSubmittingComment = ctrl.isSubmittingComment,
            bookmarkTargetItem = ctrl.bookmarkTargetItem,
            userCollections = collections,
            newCollectionName = ctrl.newCollectionName,
            isCollectionBusy = ctrl.isCollectionBusy,
            snackbarMessage = ctrl.snackbarMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FeedUiState()
    )

    init {
        refresh()
        observeNetworkReconnect()
    }

    private fun observeNetworkReconnect() {
        viewModelScope.launch {
            var wasDisconnected = !networkStatusProvider.networkStatus.value.isConnected
            networkStatusProvider.networkStatus
                .map { it.isConnected }
                .distinctUntilChanged()
                .collect { connected ->
                    if (connected && wasDisconnected) {
                        syncPendingUploadsNow(silent = true)
                        refresh()
                    }
                    wasDisconnected = !connected
                }
        }
    }

    fun syncPendingUploadsNow(silent: Boolean = false) {
        viewModelScope.launch {
            if (controls.value.isSyncingPending) return@launch
            controls.update { it.copy(isSyncingPending = true) }
            val uploadsOutcome = contentRepository.syncPendingUploadsNow()
            val socialOutcome = socialRepository?.syncPendingSocialActionsNow()
                ?: com.apexdex.app.data.repository.SyncPendingResult()
            val totalSynced = uploadsOutcome.syncedCount + socialOutcome.syncedCount
            val totalFailed = uploadsOutcome.failedCount + socialOutcome.failedCount
            val lastErr = uploadsOutcome.lastError ?: socialOutcome.lastError
            controls.update { ctrl ->
                val message = when {
                    totalSynced > 0 -> {
                        if (totalSynced == 1) {
                            "1 item pendente sincronizado!"
                        } else {
                            "$totalSynced itens pendentes sincronizados!"
                        }
                    }
                    !silent && totalFailed > 0 -> lastErr ?: "Erro ao sincronizar pendentes."
                    else -> ctrl.snackbarMessage
                }
                ctrl.copy(
                    isSyncingPending = false,
                    snackbarMessage = message
                )
            }
            if (totalSynced > 0) {
                refreshFeedContentOnly()
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            if (networkStatusProvider.networkStatus.value.isConnected) {
                contentRepository.syncPendingUploadsNow()
                socialRepository?.syncPendingSocialActionsNow()
            }
            refreshFeedContentOnly()
        }
    }

    private suspend fun refreshFeedContentOnly() {
        controls.update { it.copy(isRefreshing = true, errorMessage = null) }
        val state = uiState.value
        val uid = authRepository.sessionFlow.first().userId
        var loadedFollowingIds: Set<Int>? = null
        if (uid != null && userRepository != null) {
            userRepository.getFollowing(uid).onSuccess { list ->
                loadedFollowingIds = list.map { it.id }.toSet()
            }
        }
        val sort = if (state.isGuest) SortOption.INTERACTIONS else state.sortOption
        val singleCat = state.selectedCategories.singleOrNull()
        val result = contentRepository.refreshContents(
            category = singleCat,
            sortBy = sort
        )
        if (uid != null && socialRepository != null) {
            socialRepository.refreshUserCollections(uid)
            hydrateLikedStates(uid)
        }
        controls.update { ctrl ->
            ctrl.copy(
                isRefreshing = false,
                followingUserIds = loadedFollowingIds ?: ctrl.followingUserIds,
                hasLoadedFollowing = loadedFollowingIds != null || ctrl.hasLoadedFollowing,
                degradedServices = result.getOrDefault(emptyList()),
                errorMessage = result.exceptionOrNull()?.message
            )
        }
    }

    private fun hydrateLikedStates(currentUserId: Int) {
        val repo = socialRepository ?: return
        viewModelScope.launch {
            val items = contentRepository.observeAllContents().first()
            val toCheck = items.filter { it.id !in hydratedLikeIds }.take(25)
            for (item in toCheck) {
                hydratedLikeIds += item.id
                repo.getRatings(item.id, currentUserId).onSuccess { summary ->
                    if (summary.likedByMe) {
                        controls.update { it.copy(likedContentIds = it.likedContentIds + item.id) }
                    }
                }
            }
        }
    }

    fun selectTab(tab: FeedTabMode) {
        if (uiState.value.isGuest && tab == FeedTabMode.FOR_YOU) {
            controls.update {
                it.copy(
                    guestPromptMessage = "Inicia sessão para ver o feed 'Para Ti'."
                )
            }
            return
        }
        // Ao entrar em "Para Ti", reativa a pré-seleção automática das categorias favoritas;
        // em "Explorar", limpa os filtros para mostrar todas as categorias.
        controls.update {
            it.copy(
                activeTab = tab,
                selectedCategories = emptySet(),
                hasEditedForYouCategories = false,
                guestPromptMessage = null
            )
        }
        refresh()
    }

    fun toggleCategory(category: ContentCategory?) {
        val visibleSelected = uiState.value.selectedCategories
        controls.update { ctrl ->
            val base = if (ctrl.activeTab == FeedTabMode.FOR_YOU && !ctrl.hasEditedForYouCategories) {
                visibleSelected
            } else {
                ctrl.selectedCategories
            }
            val next = if (category == null) {
                emptySet()
            } else if (category in base) {
                base - category
            } else {
                base + category
            }
            ctrl.copy(
                selectedCategories = next,
                hasEditedForYouCategories = ctrl.activeTab == FeedTabMode.FOR_YOU || ctrl.hasEditedForYouCategories
            )
        }
        refresh()
    }

    fun deleteContent(contentId: Int) {
        viewModelScope.launch {
            val res = contentRepository.deleteContent(contentId)
            controls.update {
                it.copy(
                    snackbarMessage = if (res.isSuccess) {
                        "Publicação apagada."
                    } else {
                        res.exceptionOrNull()?.message ?: "Erro ao apagar publicação."
                    }
                )
            }
        }
    }

    fun showFeedback(message: String) {
        controls.update { it.copy(snackbarMessage = message) }
    }

    fun selectCategory(category: ContentCategory?) = toggleCategory(category)

    fun selectSortOption(option: SortOption) {
        controls.update { it.copy(sortOption = option, hasManualSort = true) }
        refresh()
    }

    fun toggleLike(item: ContentItem) {
        if (uiState.value.isGuest) {
            notifyGuestRestrictedAction("gostar de publicações")
            return
        }
        val repo = socialRepository ?: return
        val wasLiked = item.id in controls.value.likedContentIds
        val prevCount = item.likesCount
        val optimisticCount = (prevCount + if (wasLiked) -1 else 1).coerceAtLeast(0)

        controls.update { ctrl ->
            val nextLiked = if (wasLiked) ctrl.likedContentIds - item.id else ctrl.likedContentIds + item.id
            ctrl.copy(
                likedContentIds = nextLiked,
                likeCountOverrides = ctrl.likeCountOverrides + (item.id to optimisticCount)
            )
        }

        viewModelScope.launch {
            repo.toggleLike(item.id).fold(
                onSuccess = { (liked, count) ->
                    hydratedLikeIds += item.id
                    controls.update { ctrl ->
                        val nextLiked = if (liked) ctrl.likedContentIds + item.id else ctrl.likedContentIds - item.id
                        ctrl.copy(
                            likedContentIds = nextLiked,
                            likeCountOverrides = ctrl.likeCountOverrides + (item.id to count)
                        )
                    }
                },
                onFailure = { err ->
                    controls.update { ctrl ->
                        val revertedLiked = if (wasLiked) ctrl.likedContentIds + item.id else ctrl.likedContentIds - item.id
                        ctrl.copy(
                            likedContentIds = revertedLiked,
                            likeCountOverrides = ctrl.likeCountOverrides + (item.id to prevCount),
                            snackbarMessage = err.message ?: "Erro ao atualizar gosto."
                        )
                    }
                }
            )
        }
    }

    fun openCommentsSheet(item: ContentItem) {
        controls.update {
            it.copy(
                commentsTargetItem = item,
                commentsList = emptyList(),
                commentInput = "",
                isLoadingComments = true
            )
        }
        val repo = socialRepository ?: return
        viewModelScope.launch {
            val res = repo.getComments(item.id)
            controls.update { ctrl ->
                ctrl.copy(
                    isLoadingComments = false,
                    commentsList = res.getOrDefault(emptyList()),
                    snackbarMessage = res.exceptionOrNull()?.message ?: ctrl.snackbarMessage
                )
            }
        }
    }

    fun closeCommentsSheet() {
        controls.update {
            it.copy(
                commentsTargetItem = null,
                commentsList = emptyList(),
                commentInput = "",
                isLoadingComments = false,
                isSubmittingComment = false
            )
        }
    }

    fun onCommentInputChanged(text: String) {
        controls.update { it.copy(commentInput = text) }
    }

    fun submitComment() {
        if (uiState.value.isGuest) {
            closeCommentsSheet()
            notifyGuestRestrictedAction("comentar publicações")
            return
        }
        val target = controls.value.commentsTargetItem ?: return
        val text = controls.value.commentInput.trim()
        if (text.isEmpty()) return
        val repo = socialRepository ?: return

        viewModelScope.launch {
            controls.update { it.copy(isSubmittingComment = true) }
            repo.postComment(target.id, text).fold(
                onSuccess = { created ->
                    controls.update { ctrl ->
                        ctrl.copy(
                            isSubmittingComment = false,
                            commentInput = "",
                            commentsList = listOf(created) + ctrl.commentsList
                        )
                    }
                },
                onFailure = { err ->
                    controls.update {
                        it.copy(
                            isSubmittingComment = false,
                            snackbarMessage = err.message ?: "Erro ao comentar."
                        )
                    }
                }
            )
        }
    }

    fun openBookmarkSheet(item: ContentItem) {
        if (uiState.value.isGuest) {
            notifyGuestRestrictedAction("guardar publicações em listas")
            return
        }
        controls.update { it.copy(bookmarkTargetItem = item, newCollectionName = "") }
        viewModelScope.launch {
            val uid = authRepository.sessionFlow.first().userId ?: return@launch
            socialRepository?.refreshUserCollections(uid)
        }
    }

    fun closeBookmarkSheet() {
        controls.update {
            it.copy(
                bookmarkTargetItem = null,
                newCollectionName = "",
                isCollectionBusy = false
            )
        }
    }

    fun onNewCollectionNameChanged(name: String) {
        controls.update { it.copy(newCollectionName = name) }
    }

    fun toggleItemInCollection(collection: GarageCollection) {
        val target = controls.value.bookmarkTargetItem ?: return
        val repo = socialRepository ?: return
        val alreadySaved = target.id in collection.contentIds
        viewModelScope.launch {
            controls.update { it.copy(isCollectionBusy = true) }
            val res = if (alreadySaved) {
                repo.removeItemFromCollection(collection.id, target.id)
            } else {
                repo.addItemToCollection(collection.id, target.id)
            }
            controls.update {
                it.copy(
                    isCollectionBusy = false,
                    snackbarMessage = if (res.isSuccess) {
                        if (alreadySaved) "Removido de '${collection.name}'" else "Guardado em '${collection.name}'"
                    } else {
                        res.exceptionOrNull()?.message ?: "Erro ao atualizar lista."
                    }
                )
            }
        }
    }

    fun createCollectionAndAdd() {
        val target = controls.value.bookmarkTargetItem ?: return
        val name = controls.value.newCollectionName.trim()
        if (name.length < 2) return
        val repo = socialRepository ?: return
        viewModelScope.launch {
            controls.update { it.copy(isCollectionBusy = true) }
            val createdRes = repo.createCollection(name = name)
            createdRes.fold(
                onSuccess = { created ->
                    repo.addItemToCollection(created.id, target.id)
                    controls.update {
                        it.copy(
                            isCollectionBusy = false,
                            newCollectionName = "",
                            snackbarMessage = "Guardado na nova lista '${created.name}'"
                        )
                    }
                },
                onFailure = { err ->
                    controls.update {
                        it.copy(
                            isCollectionBusy = false,
                            snackbarMessage = err.message ?: "Erro ao criar lista."
                        )
                    }
                }
            )
        }
    }

    fun dismissGuestPrompt() {
        controls.update { it.copy(guestPromptMessage = null) }
    }

    fun notifyGuestRestrictedAction(actionLabel: String) {
        controls.update {
            it.copy(guestPromptMessage = "Inicia sessão para $actionLabel.")
        }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            authRepository.toggleTheme()
        }
    }

    fun openShareSheet(item: ContentItem) {
        if (uiState.value.isGuest) {
            notifyGuestRestrictedAction("enviar publicações por mensagem")
            return
        }
        controls.update { it.copy(shareTargetItem = item, shareNoteInput = "") }
        viewModelScope.launch {
            val users = userRepository?.refreshSearchUsers("")?.getOrNull() ?: emptyList()
            controls.update { it.copy(availableUsers = users) }
        }
    }

    fun searchShareUsers(query: String) {
        viewModelScope.launch {
            val users = userRepository?.refreshSearchUsers(query)?.getOrNull() ?: return@launch
            controls.update { it.copy(availableUsers = users) }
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
        val repo = socialRepository ?: return
        val note = controls.value.shareNoteInput.trim().ifEmpty {
            "Vê esta publicação no ApexDex: ${target.title}"
        }
        viewModelScope.launch {
            controls.update { it.copy(isShareBusy = true) }
            val res = repo.shareMessage(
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
                        "Enviado a @${recipient.username}"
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
}

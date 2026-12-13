package com.apexdex.app.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apexdex.app.data.model.CommentItem
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.GarageCollection
import com.apexdex.app.data.model.RatingSummary
import com.apexdex.app.data.model.UserProfile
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

data class ContentDetailUiState(
    val content: ContentItem? = null,
    val isGuest: Boolean = true,
    val currentUserId: Int? = null,
    val ratingSummary: RatingSummary? = null,
    val comments: List<CommentItem> = emptyList(),
    val userCollections: List<GarageCollection> = emptyList(),
    val availableUsers: List<UserProfile> = emptyList(),
    val commentInput: String = "",
    val newCollectionName: String = "",
    val shareMessageInput: String = "",
    val isLikedLocally: Boolean = false,
    val isLoading: Boolean = false,
    val isActionBusy: Boolean = false,
    val showGarageSheet: Boolean = false,
    val showShareUserSheet: Boolean = false,
    val guestPromptMessage: String? = null,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null,
    val isDeleted: Boolean = false
)

private data class DetailControlState(
    val ratingSummary: RatingSummary? = null,
    val comments: List<CommentItem> = emptyList(),
    val commentInput: String = "",
    val newCollectionName: String = "",
    val shareMessageInput: String = "",
    val isLikedLocally: Boolean = false,
    val isLoading: Boolean = false,
    val isActionBusy: Boolean = false,
    val showGarageSheet: Boolean = false,
    val showShareUserSheet: Boolean = false,
    val guestPromptMessage: String? = null,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null,
    val isDeleted: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class ContentDetailViewModel(
    private val contentId: Int,
    private val contentRepository: ContentRepository,
    private val socialRepository: SocialRepository,
    private val userRepository: UserRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val controls = MutableStateFlow(DetailControlState())

    private val collectionsFlow = authRepository.sessionFlow.flatMapLatest { session ->
        val uid = session.userId
        if (uid == null) flowOf(emptyList()) else socialRepository.observeUserCollections(uid)
    }

    val uiState: StateFlow<ContentDetailUiState> = combine(
        contentRepository.observeContentById(contentId),
        authRepository.sessionFlow,
        collectionsFlow,
        userRepository.searchCachedUsers(""),
        controls
    ) { item, session, collections, users, ctrl ->
        ContentDetailUiState(
            content = item,
            isGuest = !session.isLoggedIn,
            currentUserId = session.userId,
            ratingSummary = ctrl.ratingSummary,
            comments = ctrl.comments,
            userCollections = collections,
            availableUsers = users.filter { it.id != session.userId },
            commentInput = ctrl.commentInput,
            newCollectionName = ctrl.newCollectionName,
            shareMessageInput = ctrl.shareMessageInput,
            isLikedLocally = ctrl.isLikedLocally,
            isLoading = ctrl.isLoading,
            isActionBusy = ctrl.isActionBusy,
            showGarageSheet = ctrl.showGarageSheet,
            showShareUserSheet = ctrl.showShareUserSheet,
            guestPromptMessage = ctrl.guestPromptMessage,
            feedbackMessage = ctrl.feedbackMessage,
            errorMessage = ctrl.errorMessage,
            isDeleted = ctrl.isDeleted
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ContentDetailUiState(isLoading = true)
    )

    init {
        if (contentId > 0) {
            viewModelScope.launch {
                contentRepository.recordViewNonBlocking(contentId)
            }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            controls.update { it.copy(isLoading = true, errorMessage = null) }
            val session = authRepository.sessionFlow.first()
            val detailRes = contentRepository.refreshContentDetail(contentId)
            val ratingsRes = socialRepository.getRatings(contentId, session.userId)
            val commentsRes = socialRepository.getComments(contentId)

            if (session.userId != null) {
                socialRepository.refreshUserCollections(session.userId)
            }

            val loadedSummary = ratingsRes.getOrNull()
            controls.update {
                it.copy(
                    isLoading = false,
                    ratingSummary = loadedSummary ?: it.ratingSummary,
                    isLikedLocally = loadedSummary?.likedByMe ?: it.isLikedLocally,
                    comments = commentsRes.getOrNull() ?: it.comments,
                    errorMessage = detailRes.exceptionOrNull()?.message
                )
            }
        }
    }

    fun onCommentInputChanged(value: String) {
        controls.update { it.copy(commentInput = value) }
    }

    fun onNewCollectionNameChanged(value: String) {
        controls.update { it.copy(newCollectionName = value) }
    }

    fun onShareMessageChanged(value: String) {
        controls.update { it.copy(shareMessageInput = value) }
    }

    fun rateContent(score: Int) {
        if (requireRegistered("avaliar esta publicação")) return
        val clamped = score.coerceIn(1, 5)
        val uid = uiState.value.currentUserId
        val previousSummary = controls.value.ratingSummary
        val currentContent = uiState.value.content

        // Atualização otimista imediata das estrelas selecionadas
        val optimisticSummary = if (previousSummary != null) {
            previousSummary.copy(currentUserScore = clamped)
        } else {
            RatingSummary(
                contentId = contentId,
                avgRating = currentContent?.avgRating ?: clamped.toDouble(),
                totalRatings = maxOf(currentContent?.ratingsCount ?: 0, 1),
                histogram = (0..5).associateWith { if (it == clamped) 1 else 0 },
                currentUserScore = clamped,
                likedByMe = controls.value.isLikedLocally
            )
        }

        controls.update {
            it.copy(
                ratingSummary = optimisticSummary,
                isActionBusy = true,
                feedbackMessage = null,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            val res = socialRepository.rateContent(contentId, clamped, uid)
            res.fold(
                onSuccess = { summary ->
                    contentRepository.refreshContentDetail(contentId)
                    controls.update {
                        it.copy(
                            isActionBusy = false,
                            ratingSummary = summary.copy(currentUserScore = clamped),
                            feedbackMessage = "Avaliação de $clamped/5 guardada!"
                        )
                    }
                },
                onFailure = { err ->
                    controls.update {
                        it.copy(
                            isActionBusy = false,
                            ratingSummary = previousSummary,
                            errorMessage = err.message ?: "Não foi possível guardar a avaliação."
                        )
                    }
                }
            )
        }
    }

    fun toggleLike() {
        if (requireRegistered("gostar desta publicação")) return
        viewModelScope.launch {
            controls.update { it.copy(isActionBusy = true, errorMessage = null) }
            val res = socialRepository.toggleLike(contentId)
            controls.update {
                it.copy(
                    isActionBusy = false,
                    isLikedLocally = res.getOrNull()?.first ?: it.isLikedLocally,
                    errorMessage = res.exceptionOrNull()?.message
                )
            }
        }
    }

    fun postComment() {
        if (requireRegistered("comentar")) return
        val text = controls.value.commentInput.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            controls.update { it.copy(isActionBusy = true, errorMessage = null) }
            val res = socialRepository.postComment(contentId, text)
            if (res.isSuccess) {
                val refreshedComments = socialRepository.getComments(contentId).getOrNull()
                controls.update {
                    it.copy(
                        isActionBusy = false,
                        commentInput = "",
                        comments = refreshedComments ?: (it.comments + listOfNotNull(res.getOrNull()))
                    )
                }
            } else {
                controls.update {
                    it.copy(
                        isActionBusy = false,
                        errorMessage = res.exceptionOrNull()?.message
                    )
                }
            }
        }
    }

    fun openGarageSheet() {
        if (requireRegistered("guardar na tua Garagem")) return
        val uid = uiState.value.currentUserId ?: return
        controls.update { it.copy(showGarageSheet = true, feedbackMessage = null) }
        viewModelScope.launch {
            socialRepository.refreshUserCollections(uid)
        }
    }

    fun closeGarageSheet() {
        controls.update { it.copy(showGarageSheet = false) }
    }

    fun createCollectionAndAdd() {
        val name = controls.value.newCollectionName.trim()
        if (name.isEmpty()) return
        viewModelScope.launch {
            controls.update { it.copy(isActionBusy = true, errorMessage = null) }
            val created = socialRepository.createCollection(name)
            val col = created.getOrNull()
            if (col != null) {
                val added = socialRepository.addItemToCollection(col.id, contentId)
                controls.update {
                    it.copy(
                        isActionBusy = false,
                        newCollectionName = "",
                        showGarageSheet = false,
                        feedbackMessage = if (added.isSuccess) "Guardado em \"${col.name}\"!" else null,
                        errorMessage = added.exceptionOrNull()?.message
                    )
                }
            } else {
                controls.update {
                    it.copy(
                        isActionBusy = false,
                        errorMessage = created.exceptionOrNull()?.message
                    )
                }
            }
        }
    }

    fun toggleCollectionMembership(collectionId: Int, alreadyInside: Boolean) {
        viewModelScope.launch {
            controls.update { it.copy(isActionBusy = true, errorMessage = null) }
            val res = if (alreadyInside) {
                socialRepository.removeItemFromCollection(collectionId, contentId)
            } else {
                socialRepository.addItemToCollection(collectionId, contentId)
            }
            controls.update {
                it.copy(
                    isActionBusy = false,
                    feedbackMessage = if (res.isSuccess) {
                        if (alreadyInside) "Removido da garagem." else "Adicionado à garagem!"
                    } else {
                        null
                    },
                    errorMessage = res.exceptionOrNull()?.message
                )
            }
        }
    }

    fun openShareUserSheet() {
        if (requireRegistered("enviar conteúdos a outros utilizadores")) return
        controls.update { it.copy(showShareUserSheet = true, feedbackMessage = null) }
        viewModelScope.launch {
            userRepository.refreshSearchUsers("")
        }
    }

    fun closeShareUserSheet() {
        controls.update { it.copy(showShareUserSheet = false) }
    }

    fun shareWithUser(recipient: UserProfile) {
        val note = controls.value.shareMessageInput.trim().ifEmpty {
            "Vê esta publicação no ApexDex: ${uiState.value.content?.title ?: ""}"
        }
        viewModelScope.launch {
            controls.update { it.copy(isActionBusy = true, errorMessage = null) }
            val res = socialRepository.shareMessage(
                recipientId = recipient.id,
                contentId = contentId,
                message = note
            )
            controls.update {
                it.copy(
                    isActionBusy = false,
                    showShareUserSheet = false,
                    shareMessageInput = "",
                    feedbackMessage = if (res.isSuccess) "Partilhado com @${recipient.username}!" else null,
                    errorMessage = res.exceptionOrNull()?.message
                )
            }
        }
    }

    fun dismissGuestPrompt() {
        controls.update { it.copy(guestPromptMessage = null) }
    }

    fun dismissFeedback() {
        controls.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }

    fun showFeedback(message: String) {
        controls.update { it.copy(feedbackMessage = message) }
    }

    fun deleteContent() {
        viewModelScope.launch {
            controls.update { it.copy(isActionBusy = true, errorMessage = null) }
            val res = contentRepository.deleteContent(contentId)
            res.fold(
                onSuccess = {
                    controls.update { it.copy(isActionBusy = false, isDeleted = true) }
                },
                onFailure = { err ->
                    controls.update {
                        it.copy(
                            isActionBusy = false,
                            errorMessage = err.message ?: "Erro ao apagar publicação."
                        )
                    }
                }
            )
        }
    }

    private fun requireRegistered(actionLabel: String): Boolean {
        if (uiState.value.isGuest) {
            controls.update {
                it.copy(guestPromptMessage = "Inicia sessão ou cria uma conta para $actionLabel.")
            }
            return true
        }
        return false
    }
}

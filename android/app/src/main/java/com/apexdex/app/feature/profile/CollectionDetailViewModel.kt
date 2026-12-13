package com.apexdex.app.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.GarageCollection
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.data.repository.AuthRepository
import com.apexdex.app.data.repository.ContentRepository
import com.apexdex.app.data.repository.SocialRepository
import com.apexdex.app.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CollectionDetailUiState(
    val collection: GarageCollection? = null,
    val items: List<ContentItem> = emptyList(),
    val isOwner: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val shareTargetItem: ContentItem? = null,
    val shareNoteInput: String = "",
    val availableShareUsers: List<UserProfile> = emptyList(),
    val isShareBusy: Boolean = false,
    val snackbarMessage: String? = null
)

private data class CollectionDetailControls(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val shareTargetItem: ContentItem? = null,
    val shareNoteInput: String = "",
    val availableShareUsers: List<UserProfile> = emptyList(),
    val isShareBusy: Boolean = false,
    val snackbarMessage: String? = null
)

class CollectionDetailViewModel(
    private val collectionId: Int,
    private val socialRepository: SocialRepository,
    private val contentRepository: ContentRepository,
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository? = null
) : ViewModel() {

    private val controls = MutableStateFlow(CollectionDetailControls())

    val uiState: StateFlow<CollectionDetailUiState> = combine(
        socialRepository.observeCollection(collectionId),
        contentRepository.observeAllContents(),
        authRepository.sessionFlow,
        controls
    ) { col, allContents, session, ctrl ->
        val idSet = col?.contentIds?.toSet() ?: emptySet()
        val items = allContents.filter { it.id in idSet }
        CollectionDetailUiState(
            collection = col,
            items = items,
            isOwner = col != null && session.userId == col.userId,
            isLoading = ctrl.isLoading,
            errorMessage = ctrl.errorMessage,
            shareTargetItem = ctrl.shareTargetItem,
            shareNoteInput = ctrl.shareNoteInput,
            availableShareUsers = ctrl.availableShareUsers,
            isShareBusy = ctrl.isShareBusy,
            snackbarMessage = ctrl.snackbarMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CollectionDetailUiState(isLoading = true)
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            controls.update { it.copy(isLoading = true, errorMessage = null) }
            val res = contentRepository.refreshContents()
            controls.update { it.copy(isLoading = false, errorMessage = res.exceptionOrNull()?.message) }
        }
    }

    fun removeItem(contentId: Int) {
        viewModelScope.launch {
            controls.update { it.copy(isLoading = true, errorMessage = null) }
            val res = socialRepository.removeItemFromCollection(collectionId, contentId)
            controls.update { it.copy(isLoading = false, errorMessage = res.exceptionOrNull()?.message) }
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
        viewModelScope.launch {
            controls.update { it.copy(isShareBusy = true) }
            val note = controls.value.shareNoteInput.trim().ifBlank {
                "Olha esta publicação no ApexDex: ${item.title}"
            }
            val result = socialRepository.shareMessage(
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

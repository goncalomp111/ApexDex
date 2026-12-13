package com.apexdex.app.feature.social

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.DirectMessage
import com.apexdex.app.data.model.InboxThread
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.data.repository.AuthRepository
import com.apexdex.app.data.repository.ContentRepository
import com.apexdex.app.data.repository.SocialRepository
import com.apexdex.app.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MessagesUiState(
    val activeOtherUserId: Int? = null,
    val activeOtherUser: UserProfile? = null,
    val currentUserId: Int? = null,
    val isGuest: Boolean = true,
    val inboxThreads: List<InboxThread> = emptyList(),
    val threadMessages: List<DirectMessage> = emptyList(),
    val sharedContentsById: Map<Int, ContentItem> = emptyMap(),
    val availableUsers: List<UserProfile> = emptyList(),
    val showNewMessageSheet: Boolean = false,
    val messageInput: String = "",
    val isLoading: Boolean = false,
    val isSending: Boolean = false,
    val errorMessage: String? = null
)

private data class MessagesControls(
    val activeOtherUserId: Int? = null,
    val activeOtherUser: UserProfile? = null,
    val inboxThreads: List<InboxThread> = emptyList(),
    val threadMessages: List<DirectMessage> = emptyList(),
    val availableUsers: List<UserProfile> = emptyList(),
    val showNewMessageSheet: Boolean = false,
    val messageInput: String = "",
    val isLoading: Boolean = false,
    val isSending: Boolean = false,
    val errorMessage: String? = null
)

class MessagesViewModel(
    initialOtherUserId: Int?,
    private val socialRepository: SocialRepository,
    private val userRepository: UserRepository,
    authRepository: AuthRepository,
    private val contentRepository: ContentRepository? = null
) : ViewModel() {

    private val controls = MutableStateFlow(MessagesControls(activeOtherUserId = initialOtherUserId))

    private val cachedContentsFlow = contentRepository?.observeAllContents() ?: flowOf(emptyList())

    val uiState: StateFlow<MessagesUiState> = combine(
        authRepository.sessionFlow,
        cachedContentsFlow,
        controls
    ) { session, contents, ctrl ->
        MessagesUiState(
            activeOtherUserId = ctrl.activeOtherUserId,
            activeOtherUser = ctrl.activeOtherUser,
            currentUserId = session.userId,
            isGuest = !session.isLoggedIn,
            inboxThreads = ctrl.inboxThreads,
            threadMessages = ctrl.threadMessages,
            sharedContentsById = contents.associateBy { it.id },
            availableUsers = ctrl.availableUsers.filter { it.id != session.userId },
            showNewMessageSheet = ctrl.showNewMessageSheet,
            messageInput = ctrl.messageInput,
            isLoading = ctrl.isLoading,
            isSending = ctrl.isSending,
            errorMessage = ctrl.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MessagesUiState(activeOtherUserId = initialOtherUserId)
    )

    init {
        refresh()
    }

    fun refresh() {
        val otherId = controls.value.activeOtherUserId
        viewModelScope.launch {
            controls.update { it.copy(isLoading = true, errorMessage = null) }
            if (otherId != null) {
                val uRes = userRepository.refreshUserProfile(otherId)
                val tRes = socialRepository.getThread(otherId)
                val messages = tRes.getOrDefault(emptyList())
                controls.update {
                    it.copy(
                        isLoading = false,
                        activeOtherUser = uRes.getOrNull() ?: it.activeOtherUser,
                        threadMessages = messages,
                        errorMessage = tRes.exceptionOrNull()?.message
                    )
                }
                // Pré-carrega metadados das publicações partilhadas no chat
                messages.mapNotNull { it.contentId }.distinct().forEach { cid ->
                    if (!uiState.value.sharedContentsById.containsKey(cid)) {
                        contentRepository?.refreshContentDetail(cid)
                    }
                }
            } else {
                val iRes = socialRepository.getInbox()
                controls.update {
                    it.copy(
                        isLoading = false,
                        inboxThreads = iRes.getOrDefault(emptyList()),
                        errorMessage = iRes.exceptionOrNull()?.message
                    )
                }
            }
        }
    }

    fun openNewMessageSheet() {
        controls.update { it.copy(showNewMessageSheet = true) }
        viewModelScope.launch {
            val users = userRepository.refreshSearchUsers("").getOrNull() ?: emptyList()
            controls.update { it.copy(availableUsers = users) }
        }
    }

    fun searchUsersForNewMessage(query: String) {
        viewModelScope.launch {
            val users = userRepository.refreshSearchUsers(query).getOrNull() ?: return@launch
            controls.update { it.copy(availableUsers = users) }
        }
    }

    fun closeNewMessageSheet() {
        controls.update { it.copy(showNewMessageSheet = false) }
    }

    fun startConversationWith(user: UserProfile) {
        controls.update {
            it.copy(
                showNewMessageSheet = false,
                activeOtherUserId = user.id,
                activeOtherUser = user,
                threadMessages = emptyList()
            )
        }
        refresh()
    }

    fun openThread(otherUserId: Int) {
        controls.update { it.copy(activeOtherUserId = otherUserId, threadMessages = emptyList()) }
        refresh()
    }

    fun backToInbox() {
        controls.update { it.copy(activeOtherUserId = null, activeOtherUser = null) }
        refresh()
    }

    fun onMessageInputChanged(value: String) {
        controls.update { it.copy(messageInput = value) }
    }

    fun sendReply() {
        val otherId = controls.value.activeOtherUserId ?: return
        val text = controls.value.messageInput.trim()
        if (text.isEmpty()) return

        viewModelScope.launch {
            controls.update { it.copy(isSending = true, errorMessage = null) }
            val res = socialRepository.shareMessage(
                recipientId = otherId,
                contentId = null,
                message = text
            )
            if (res.isSuccess) {
                val refreshed = socialRepository.getThread(otherId).getOrNull()
                controls.update {
                    it.copy(
                        isSending = false,
                        messageInput = "",
                        threadMessages = refreshed ?: (it.threadMessages + listOfNotNull(res.getOrNull()))
                    )
                }
            } else {
                controls.update {
                    it.copy(
                        isSending = false,
                        errorMessage = res.exceptionOrNull()?.message
                    )
                }
            }
        }
    }
}

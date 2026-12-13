package com.apexdex.app.feature.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apexdex.app.data.model.AppNotification
import com.apexdex.app.data.repository.AuthRepository
import com.apexdex.app.data.repository.NotificationRepository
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

data class NotificationsUiState(
    val notifications: List<AppNotification> = emptyList(),
    val unreadCount: Int = 0,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsViewModel(
    private val notificationRepository: NotificationRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val loadingState = MutableStateFlow(false to (null as String?))

    private val notificationsFlow = authRepository.sessionFlow.flatMapLatest { session ->
        val uid = session.userId
        if (uid == null) flowOf(emptyList()) else notificationRepository.observeNotifications(uid)
    }

    val uiState: StateFlow<NotificationsUiState> = combine(
        notificationsFlow,
        loadingState
    ) { list, (loading, error) ->
        NotificationsUiState(
            notifications = list,
            unreadCount = list.count { !it.isRead },
            isLoading = loading,
            errorMessage = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NotificationsUiState(isLoading = true)
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val uid = authRepository.sessionFlow.first().userId ?: return@launch
            loadingState.update { true to null }
            val res = notificationRepository.refreshNotifications(uid)
            loadingState.update { false to res.exceptionOrNull()?.message }
        }
    }

    fun markAsRead(notificationId: Int) {
        viewModelScope.launch {
            notificationRepository.markAsRead(notificationId)
        }
    }
}

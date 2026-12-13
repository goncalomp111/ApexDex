package com.apexdex.app.feature.auth

import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

enum class AuthScreenMode {
    WELCOME,
    LOGIN,
    REGISTER
}

data class AuthUiState(
    val mode: AuthScreenMode = AuthScreenMode.WELCOME,
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val fullName: String = "",
    val bio: String = "",
    val selectedInterests: Set<ContentCategory> = setOf(
        ContentCategory.ROAD_TRIP,
        ContentCategory.CAR_SPOTTING
    ),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun setMode(mode: AuthScreenMode) {
        _uiState.update { it.copy(mode = mode, errorMessage = null) }
    }

    fun onUsernameChanged(value: String) {
        _uiState.update { it.copy(username = value, errorMessage = null) }
    }

    fun onEmailChanged(value: String) {
        _uiState.update { it.copy(email = value, errorMessage = null) }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onFullNameChanged(value: String) {
        _uiState.update { it.copy(fullName = value) }
    }

    fun onBioChanged(value: String) {
        _uiState.update { it.copy(bio = value) }
    }

    fun toggleInterest(category: ContentCategory) {
        _uiState.update { current ->
            val updated = current.selectedInterests.toMutableSet()
            if (!updated.add(category)) updated.remove(category)
            current.copy(selectedInterests = updated)
        }
    }

    fun submitLogin() {
        val state = _uiState.value
        if (state.username.isBlank() || state.password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Preenche o username e a palavra-passe.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = authRepository.login(state.username, state.password)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = result.exceptionOrNull()?.message
                )
            }
        }
    }

    fun submitRegister() {
        val state = _uiState.value
        if (state.username.length < 3 || state.email.isBlank() || state.password.length < 6) {
            _uiState.update {
                it.copy(errorMessage = "Username (mín. 3), email válido e palavra-passe (mín. 6) são obrigatórios.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = authRepository.register(
                username = state.username,
                email = state.email,
                password = state.password,
                fullName = state.fullName,
                bio = state.bio,
                interests = state.selectedInterests.map { it.apiValue }
            )
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = result.exceptionOrNull()?.message
                )
            }
        }
    }

    fun continueAsGuest() {
        viewModelScope.launch {
            authRepository.enterGuestMode()
        }
    }
}

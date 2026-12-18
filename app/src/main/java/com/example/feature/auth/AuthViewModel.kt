package com.example.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.common.UserSession
import com.example.core.database.BusinessSettingsEntity
import com.example.core.security.ThemeModePreference
import com.example.data.repository.AuthRepository
import com.example.data.repository.SettingsBackupRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class AuthViewModel(
    private val authRepo: AuthRepository,
    settingsRepo: SettingsBackupRepository
) : ViewModel() {

    val needsOwnerBootstrap: StateFlow<Boolean?> = authRepo.needsOwnerBootstrap
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val currentSession: StateFlow<UserSession?> = authRepo.currentSession
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val themeMode: StateFlow<ThemeModePreference> = authRepo.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeModePreference.SYSTEM)

    val businessSettings: StateFlow<BusinessSettingsEntity> = settingsRepo.observeBusinessSettings()
        .combine(MutableStateFlow(Unit)) { settings, _ -> settings ?: BusinessSettingsEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BusinessSettingsEntity())

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun bootstrapOwner(name: String, username: String, email: String, password: String, confirm: String) {
        if (password != confirm) {
            _uiState.update { it.copy(errorMessage = "Konfirmasi password tidak cocok.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            authRepo.bootstrapOwner(name, username, email, password)
                .onSuccess {
                    _uiState.update { it.copy(isLoading = false, successMessage = "Akun Owner berhasil dibuat.") }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Gagal membuat akun Owner.") }
                }
        }
    }

    fun login(identifier: String, password: String, rememberMe: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            authRepo.login(identifier, password, rememberMe)
                .onSuccess {
                    _uiState.update { it.copy(isLoading = false) }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Login gagal.") }
                }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepo.logout(currentSession.value)
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    class Factory(
        private val authRepo: AuthRepository,
        private val settingsRepo: SettingsBackupRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthViewModel(authRepo, settingsRepo) as T
        }
    }
}

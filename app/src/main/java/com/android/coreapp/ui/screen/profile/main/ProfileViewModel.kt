package com.android.coreapp.ui.screen.profile.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.domain.common.Constant
import com.android.domain.common.SchoolProvider
import com.android.domain.repository.SessionRepository
import com.android.domain.usecase.auth.SignOutUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val sessionRepository: SessionRepository,
    private val signOutUseCase: SignOutUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ProfileEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        onEvent(ProfileEvent.LoadProfile)
    }

    fun onEvent(event: ProfileEvent) {
        when (event) {
            is ProfileEvent.LoadProfile -> loadCurrentUser()
            is ProfileEvent.Refresh -> loadCurrentUser(forceRefresh = true)
            is ProfileEvent.OnEditProfileClick -> {
                viewModelScope.launch {
                    _effect.trySend(ProfileEffect.NavigateToEditProfile)
                }
            }
            is ProfileEvent.OnAttendanceHistoryClick -> {
                viewModelScope.launch {
                    _effect.trySend(ProfileEffect.NavigateToAttendanceHistory)
                }
            }
            is ProfileEvent.OnLetterListClick -> {
                viewModelScope.launch {
                    _effect.trySend(ProfileEffect.NavigateToLetterList)
                }
            }
            is ProfileEvent.OnPrivacyPolicyClick -> {
                viewModelScope.launch {
                    _effect.trySend(ProfileEffect.NavigateToPrivacyPolicy)
                }
            }
            is ProfileEvent.OnTermsConditionsClick -> {
                viewModelScope.launch {
                    _effect.trySend(ProfileEffect.NavigateToTermsConditions)
                }
            }
            is ProfileEvent.OnLogoutClick -> {
                _uiState.update { it.copy(showLogoutDialog = true) }
            }
            is ProfileEvent.OnDismissLogoutDialog -> {
                _uiState.update { it.copy(showLogoutDialog = false) }
            }
            is ProfileEvent.OnConfirmLogout -> {
                _uiState.update { it.copy(showLogoutDialog = false) }
                performLogout()
            }
        }
    }

    private fun performLogout() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingOut = true) }
            try {
                signOutUseCase()

                sessionRepository.clearSession()
                sessionRepository.clearBaseUrl()
                SchoolProvider.setCurrentBaseUrl(null)
                
                _effect.trySend(ProfileEffect.NavigateToLogin)
            } catch (e: Exception) {
                sessionRepository.clearSession()
                sessionRepository.clearBaseUrl()
                SchoolProvider.setCurrentBaseUrl(null)
                _effect.trySend(ProfileEffect.NavigateToLogin)
                _effect.trySend(ProfileEffect.ShowToast("Logout selesai dengan peringatan: ${e.message}"))
            } finally {
                _uiState.update { it.copy(isLoggingOut = false) }
            }
        }
    }

    private fun loadCurrentUser(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val userName = sessionRepository.getCachedUserName() ?: ""
                val userEmail = sessionRepository.getCachedUserEmail() ?: ""
                val userProfile = sessionRepository.getCachedUserProfile()

                _uiState.update { 
                    it.copy(
                        isLoading = false,
                        userName = userName,
                        userEmail = userEmail,
                        userProfileImage = userProfile?.let { path -> Constant.getAssetUrl(path) },
                        error = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update { 
                    it.copy(
                        isLoading = false,
                        error = e.message ?: "Gagal memuat profil"
                    )
                }
            }
        }
    }
}

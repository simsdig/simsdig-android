package com.android.coreapp.ui.screen.profile.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.data.utils.Constant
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
                    _effect.send(ProfileEffect.NavigateToEditProfile)
                }
            }
            is ProfileEvent.OnLetterListClick -> {
                viewModelScope.launch {
                    _effect.send(ProfileEffect.NavigateToLetterList)
                }
            }
            is ProfileEvent.OnPrivacyPolicyClick -> {
                viewModelScope.launch {
                    _effect.send(ProfileEffect.NavigateToPrivacyPolicy)
                }
            }
            is ProfileEvent.OnTermsConditionsClick -> {
                viewModelScope.launch {
                    _effect.send(ProfileEffect.NavigateToTermsConditions)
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
                // Panggil API logout, tapi jangan biarkan kegagalan API menghentikan proses pembersihan lokal
                signOutUseCase()

                sessionRepository.clearSession()
                
                _effect.send(ProfileEffect.NavigateToLogin)
            } catch (e: Exception) {
                // Jika terjadi crash/error tak terduga, tetap upayakan bersihkan data lokal
                sessionRepository.clearSession()
                _effect.send(ProfileEffect.NavigateToLogin)
                _effect.send(ProfileEffect.ShowToast("Logout selesai dengan peringatan: ${e.message}"))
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

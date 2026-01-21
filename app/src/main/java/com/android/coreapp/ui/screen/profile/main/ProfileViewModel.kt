package com.android.coreapp.ui.screen.profile.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.data.source.local.datastore.AuthPreferences
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val authPreferences: AuthPreferences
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
        }
    }

    private fun loadCurrentUser(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val userName = authPreferences.getUserName() ?: ""
                val userEmail = authPreferences.getUserEmail() ?: ""
                val userProfile = authPreferences.getUserProfile()

                _uiState.update { 
                    it.copy(
                        isLoading = false,
                        userName = userName,
                        userEmail = userEmail,
                        userProfileImage = userProfile,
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

package com.android.coreapp.ui.screen.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.coreapp.ui.components.ToastType
import com.android.coreapp.ui.navigation.Screen
import com.android.data.source.local.datastore.AuthPreferences
import com.android.data.utils.AuthTokenProvider
import com.android.domain.common.Resource
import com.android.domain.usecase.auth.GetSessionUseCase
import com.android.domain.usecase.auth.SignOutUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeViewModel(
    private val getSessionUseCase: GetSessionUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val authPreferences: AuthPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<HomeEffect>()
    val effect = _effect.receiveAsFlow()

    companion object {
        private const val TAG = "HomeViewModel"
    }

    init {
        loadUserData()
        checkSession()
    }

    fun onEvent(event: HomeEvent) {
        when (event) {
            is HomeEvent.LoadUserData -> loadUserData()
            is HomeEvent.OnLogoutClick -> logout()
            is HomeEvent.OnSettingsClick -> {
                viewModelScope.launch { 
                    _effect.send(HomeEffect.NavigateTo(Screen.Settings.route)) 
                }
            }
            is HomeEvent.OnNotificationClick -> {
                viewModelScope.launch {
                    _effect.send(HomeEffect.ShowToast("Notifikasi belum tersedia", ToastType.INFO))
                }
            }
            is HomeEvent.OnMenuClick -> {
                viewModelScope.launch {
                    _effect.send(HomeEffect.NavigateTo(event.route))
                }
            }
            is HomeEvent.OnFeatureComingSoon -> {
                viewModelScope.launch {
                    _effect.send(HomeEffect.ShowToast("Fitur Segera Hadir", ToastType.INFO))
                }
            }
        }
    }

    private fun loadUserData() {
        viewModelScope.launch {
            try {
                val userName = authPreferences.getUserName() ?: ""
                val userEmail = authPreferences.getUserEmail() ?: ""
                val userProfile = authPreferences.getUserProfile()

                _uiState.update { 
                    it.copy(
                        userName = userName,
                        userEmail = userEmail,
                        userProfile = userProfile
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load user data: ${e.message}")
            }
        }
    }

    private fun checkSession() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            try {
                when (val result = getSessionUseCase.invoke()) {
                    is Resource.Success -> {
                        result.data?.user?.let { user ->
                            authPreferences.saveSession(
                                token = authPreferences.getToken() ?: "",
                                userId = user.id,
                                userName = user.name,
                                userEmail = user.email,
                                userProfile = user.image
                            )

                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    isSessionValid = true,
                                    userProfile = user.image
                                )
                            }
                        }
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Session invalid: ${result.message}")
                        handleSessionExpired()
                    }
                    is Resource.Loading -> {}
                    else -> {}
                }
            } catch (e: Exception) {
                Log.e(TAG, "Session check failed: ${e.message}")
                handleSessionExpired()
            }
        }
    }

    private suspend fun handleSessionExpired() {
        Log.d(TAG, "Handling session expired")
        authPreferences.clear()
        AuthTokenProvider.setToken(null)

        _uiState.update { 
            it.copy(
                isLoading = false,
                isSessionValid = false
            )
        }
        _effect.send(HomeEffect.NavigateToLogin("Sesi Anda Telah Berakhir"))
    }

    private fun logout() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            try {
                signOutUseCase.invoke(success = true)

                authPreferences.clear()
                AuthTokenProvider.setToken(null)
                
                _uiState.update { it.copy(isLoading = false) }
                _effect.send(HomeEffect.NavigateToLogin("Berhasil Keluar"))

            } catch (e: Exception) {
                Log.e(TAG, "Logout failed: ${e.message}")
                authPreferences.clear()
                AuthTokenProvider.setToken(null)
                
                _uiState.update { it.copy(isLoading = false) }
                _effect.send(HomeEffect.NavigateToLogin())
            }
        }
    }
}
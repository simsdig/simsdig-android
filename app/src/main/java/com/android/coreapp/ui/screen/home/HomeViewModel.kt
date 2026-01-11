package com.android.coreapp.ui.screen.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.data.source.local.datastore.AuthPreferences
import com.android.data.utils.AuthTokenProvider
import com.android.domain.common.Resource
import com.android.domain.usecase.auth.GetSessionUseCase
import com.android.domain.usecase.auth.SignOutUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = false,
    val isSessionValid: Boolean = true,
    val shouldNavigateToLogin: Boolean = false,
    val userName: String? = null,
    val userEmail: String? = null,
    val userProfile: String? = null,
    val errorMessage: String? = null,
    val logoutSuccess: Boolean? = null
)

class HomeViewModel(
    private val getSessionUseCase: GetSessionUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val authPreferences: AuthPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    companion object {
        private const val TAG = "HomeViewModel"
    }

    init {
        loadUserData()
    }

    /**
     * Load user data from local storage
     */
    private fun loadUserData() {
        viewModelScope.launch {
            try {
                val userName = authPreferences.getUserName()
                val userEmail = authPreferences.getUserEmail()
                val userProfile = authPreferences.getUserProfile()

                _uiState.value = _uiState.value.copy(
                    userName = userName,
                    userEmail = userEmail,
                    userProfile = userProfile
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load user data: ${e.message}")
            }
        }
    }

    /**
     * Check if session is still valid with backend
     * Call this periodically or when app resumes
     */
    fun checkSession() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            try {
                when (val result = getSessionUseCase.invoke()) {
                    is Resource.Success -> {
                        Log.d(TAG, "Session is valid")

                        // Update user data from session
                        result.data?.user?.let { user ->
                            authPreferences.saveSession(
                                token = authPreferences.getToken() ?: "",
                                userId = user.id,
                                userName = user.name,
                                userEmail = user.email,
                                userProfile = user.image
                            )

                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                isSessionValid = true,
                                userName = user.name,
                                userEmail = user.email,
                                userProfile = user.image
                            )
                        }
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Session invalid: ${result.message}")
                        handleSessionExpired()
                    }
                    is Resource.Loading -> {
                        // Still loading
                    }

                    else -> {}
                }
            } catch (e: Exception) {
                Log.e(TAG, "Session check failed: ${e.message}")
                handleSessionExpired()
            }
        }
    }

    /**
     * Handle session expired - clear data and navigate to login
     */
    private suspend fun handleSessionExpired() {
        Log.d(TAG, "Handling session expired")

        // Clear all session data
        authPreferences.clear()
        AuthTokenProvider.setToken(null)

        _uiState.value = _uiState.value.copy(
            isLoading = false,
            isSessionValid = false,
            shouldNavigateToLogin = true
        )
    }

    /**
     * Logout user
     */
    fun logout() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            try {
                Log.d(TAG, "Logging out user - calling sign out API")

                // Call sign out API
                when (val result = signOutUseCase.invoke(success = true)) {
                    is Resource.Success -> {
                        Log.d(TAG, "Sign out API successful")

                        // Clear local data
                        authPreferences.clear()
                        AuthTokenProvider.setToken(null)

                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            logoutSuccess = true
                        )
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Sign out API failed: ${result.message}")

                        // Clear local data even if API fails
                        authPreferences.clear()
                        AuthTokenProvider.setToken(null)

                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            logoutSuccess = false
                        )
                    }
                    else -> {}
                }
            } catch (e: Exception) {
                Log.e(TAG, "Logout failed: ${e.message}")

                // Still try to clear local data
                try {
                    authPreferences.clear()
                    AuthTokenProvider.setToken(null)
                } catch (clearError: Exception) {
                    Log.e(TAG, "Failed to clear local data: ${clearError.message}")
                }

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    logoutSuccess = false
                )
            }
        }
    }

    /**
     * Reset navigation flag after navigation completed
     */
    fun onNavigatedToLogin() {
        _uiState.value = _uiState.value.copy(shouldNavigateToLogin = false)
    }

    /**
     * Reset logout state after toast is shown
     */
    fun resetLogoutState() {
        _uiState.value = _uiState.value.copy(logoutSuccess = null)
    }
}


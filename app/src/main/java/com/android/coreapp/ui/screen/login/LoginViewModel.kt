package com.android.coreapp.ui.screen.login

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.data.source.local.datastore.AuthPreferences
import com.android.data.utils.AuthTokenProvider
import com.android.domain.common.Resource
import com.android.domain.usecase.auth.GetSessionUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LoginUiState(
    val isLoading: Boolean = false,
    val isLoggedIn: Boolean = false,
    val errorMessage: String? = null,
    val sessionToken: String? = null,
    val sessionData: String? = null,
    val userName: String? = null,
    val userEmail: String? = null,
    val userProfile: String? = null
)

class LoginViewModel(
    private val getSessionUseCase: GetSessionUseCase,
    private val authPreferences: AuthPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    companion object {
        private const val TAG = "LoginViewModel"
    }

    /**
     * Handle session token received from WebView cookie
     * 1. Set token for API calls
     * 2. Call getSession API to get full session data
     * 3. Save to DataStore
     * 4. Navigate to HomeScreen
     */
    fun saveSessionFromCookie(token: String, sessionData: String?) {
        viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(isLoading = true)

                Log.d(TAG, "Session token received from cookie: $token")

                // Step 1: Set token for API calls
                AuthTokenProvider.setToken(token)

                // Step 2: Call getSession API to get full session data
                Log.d(TAG, "Calling getSession API...")
                when (val result = getSessionUseCase.invoke()) {
                    is Resource.Success -> {
                        val session = result.data
                        Log.d(TAG, "getSession success: ${session?.user?.name}")

                        // Step 3: Save complete session data to DataStore
                        authPreferences.saveSession(
                            token = token,
                            sessionData = sessionData,
                            userId = session?.user?.id,
                            userName = session?.user?.name,
                            userEmail = session?.user?.email,
                            userProfile = session?.user?.image
                        )

                        // Step 4: Update UI state to trigger navigation
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            isLoggedIn = true,
                            sessionToken = token,
                            sessionData = sessionData,
                            userName = session?.user?.name,
                            userEmail = session?.user?.email,
                            errorMessage = null
                        )

                        Log.d(TAG, "Session saved successfully, ready to navigate to HomeScreen")
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "getSession failed: ${result.message}")

                        // Still save the token, but without full session data
                        authPreferences.saveSession(
                            token = token,
                            sessionData = sessionData
                        )

                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            isLoggedIn = true,
                            sessionToken = token,
                            sessionData = sessionData,
                            errorMessage = null
                        )

                        Log.d(TAG, "Token saved (without full session), navigating to HomeScreen")
                    }
                    else -> {
                        // Loading or other states
                        Log.d(TAG, "getSession loading...")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save session: ${e.message}")

                // Try to save at least the token
                try {
                    authPreferences.saveToken(token)
                    AuthTokenProvider.setToken(token)

                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        isLoggedIn = true,
                        sessionToken = token,
                        errorMessage = null
                    )
                } catch (_: Exception) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = "Failed to save session: ${e.message}"
                    )
                }
            }
        }
    }

    /**
     * Clear session data (logout)
     */
    fun clearSession() {
        viewModelScope.launch {
            try {
                authPreferences.clear()
                AuthTokenProvider.setToken(null)

                _uiState.value = LoginUiState() // Reset state

                Log.d(TAG, "Session cleared")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to clear session: ${e.message}")
            }
        }
    }

    /**
     * Reset error message
     */
    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }
}
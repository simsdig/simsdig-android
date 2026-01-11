package com.android.coreapp.ui.screen.splash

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

sealed class SplashState {
    object Loading : SplashState()
    object NavigateToLogin : SplashState()
    object NavigateToHome : SplashState()
    data class Error(val message: String) : SplashState()
}

class SplashViewModel(
    private val getSessionUseCase: GetSessionUseCase,
    private val authPreferences: AuthPreferences
) : ViewModel() {

    private val _splashState = MutableStateFlow<SplashState>(SplashState.Loading)
    val splashState: StateFlow<SplashState> = _splashState.asStateFlow()

    companion object {
        private const val TAG = "SplashViewModel"
    }

    init {
        checkSession()
    }

    /**
     * Check if user has valid session
     * Flow:
     * 1. Check if token exists in DataStore
     * 2. If token exists, validate with backend (getSession)
     * 3. If valid, navigate to Home
     * 4. If invalid or no token, navigate to Login
     */
    fun checkSession() {
        viewModelScope.launch {
            _splashState.value = SplashState.Loading

            try {
                // Step 1: Check if token exists locally
                val localToken = authPreferences.getToken()
                Log.d(TAG, "Local token exists: ${!localToken.isNullOrEmpty()}")

                if (localToken.isNullOrEmpty()) {
                    Log.d(TAG, "No local token, navigating to login")
                    _splashState.value = SplashState.NavigateToLogin
                    return@launch
                }

                // Set token for API calls
                AuthTokenProvider.setToken(localToken)

                // Step 2: Validate session with backend
                when (val result = getSessionUseCase.invoke()) {
                    is Resource.Success -> {
                        val session = result.data

                        // Update local data with fresh session info
                        session?.user?.let { user ->
                            authPreferences.saveSession(
                                token = localToken,
                                userId = user.id,
                                userName = user.name,
                                userEmail = user.email,
                                userProfile = user.image
                            )
                        }

                        _splashState.value = SplashState.NavigateToHome
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Session validation failed: ${result.message}")

                        // Clear invalid session data
                        authPreferences.clear()
                        AuthTokenProvider.setToken(null)

                        _splashState.value = SplashState.NavigateToLogin
                    }
                    else -> {
                        // Loading or other states
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error checking session: ${e.message}")

                // Clear session on error
                authPreferences.clear()
                AuthTokenProvider.setToken(null)

                _splashState.value = SplashState.NavigateToLogin
            }
        }
    }
}


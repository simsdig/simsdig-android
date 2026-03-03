package com.android.coreapp.ui.screen.splash

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.domain.common.Resource
import com.android.domain.repository.SessionRepository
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
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _splashState = MutableStateFlow<SplashState>(SplashState.Loading)
    val splashState: StateFlow<SplashState> = _splashState.asStateFlow()

    companion object {
        private const val TAG = "SplashViewModel"
    }

    init {
        checkSession()
    }

    fun checkSession() {
        viewModelScope.launch {
            _splashState.value = SplashState.Loading

            try {
                val localToken = sessionRepository.getToken()
                Log.d(TAG, "Local token exists: ${!localToken.isNullOrEmpty()}")

                if (localToken.isNullOrEmpty()) {
                    Log.d(TAG, "No local token, navigating to login")
                    _splashState.value = SplashState.NavigateToLogin
                    return@launch
                }

                // Set token for API calls via repository
                sessionRepository.saveToken(localToken)

                when (val result = getSessionUseCase()) {
                    is Resource.Success -> {
                        val session = result.data

                        session?.user?.let { user ->
                            sessionRepository.saveSession(
                                token = localToken,
                                userId = user.id,
                                userName = user.name,
                                userEmail = user.email,
                                userProfile = user.image
                            )

                            // Save permissions and roles from session
                            user.permissions?.filterNotNull()?.let { permissions ->
                                sessionRepository.savePermissions(permissions)
                            }
                            user.roles?.filterNotNull()?.let { roles ->
                                sessionRepository.saveRoles(roles)
                            }
                        }

                        _splashState.value = SplashState.NavigateToHome
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Session validation failed: ${result.message}")
                        sessionRepository.clearSession()
                        _splashState.value = SplashState.NavigateToLogin
                    }
                    else -> {}
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error checking session: ${e.message}")
                sessionRepository.clearSession()
                _splashState.value = SplashState.NavigateToLogin
            }
        }
    }
}

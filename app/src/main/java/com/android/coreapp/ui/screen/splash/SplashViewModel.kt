package com.android.coreapp.ui.screen.splash

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.coreapp.BuildConfig
import com.android.domain.common.AuthTokenProvider
import com.android.domain.common.SchoolProvider
import com.android.domain.repository.SessionRepository
import com.android.domain.usecase.user.GetCurrentUserUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class SplashState {
    object Loading : SplashState()
    object NavigateToSchoolSelection : SplashState()
    object NavigateToLogin : SplashState()
    object NavigateToHome : SplashState()
    data class Error(val message: String) : SplashState()
}

class SplashViewModel(
    private val sessionRepository: SessionRepository,
    private val getCurrentUserUseCase: GetCurrentUserUseCase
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
                    Log.d(TAG, "No local token, checking build flavor")
                    if (BuildConfig.IS_DEVELOPMENT) {
                        Log.d(TAG, "Development flavor, navigating to login")
                        SchoolProvider.setCurrentBaseUrl(BuildConfig.STAGING_BASE_URL)
                        _splashState.value = SplashState.NavigateToLogin
                    } else {
                        Log.d(TAG, "Production flavor, navigating to school selection")
                        _splashState.value = SplashState.NavigateToSchoolSelection
                    }
                    return@launch
                }

                val savedBaseUrl = sessionRepository.getBaseUrl()
                Log.d(TAG, "Saved BASE_URL: $savedBaseUrl")
                if (savedBaseUrl.isNullOrEmpty()) {
                    Log.d(TAG, "No saved BASE_URL, checking build flavor")
                    sessionRepository.clearSession()
                    if (BuildConfig.IS_DEVELOPMENT) {
                        SchoolProvider.setCurrentBaseUrl(BuildConfig.STAGING_BASE_URL)
                        _splashState.value = SplashState.NavigateToLogin
                    } else {
                        _splashState.value = SplashState.NavigateToSchoolSelection
                    }
                    return@launch
                }

                // Restore session state for API calls
                SchoolProvider.setCurrentBaseUrl(savedBaseUrl)
                AuthTokenProvider.setToken(localToken)

                // Refresh user data so userType is populated before downstream screens.
                try {
                    Log.d(TAG, "Prefetching current user on splash...")
                    getCurrentUserUseCase().collect { resource ->
                        Log.d(TAG, "Splash prefetch result: $resource")
                    }
                    Log.d(TAG, "Splash prefetch done")
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to refresh current user on splash, continuing", e)
                }

                Log.d(TAG, "Session restored, navigating to HOME")
                _splashState.value = SplashState.NavigateToHome

            } catch (e: Exception) {
                Log.e(TAG, "Error checking session: ${e.message}")
                if (BuildConfig.IS_DEVELOPMENT) {
                    SchoolProvider.setCurrentBaseUrl(BuildConfig.STAGING_BASE_URL)
                    _splashState.value = SplashState.NavigateToLogin
                } else {
                    _splashState.value = SplashState.NavigateToSchoolSelection
                }
            }
        }
    }
}

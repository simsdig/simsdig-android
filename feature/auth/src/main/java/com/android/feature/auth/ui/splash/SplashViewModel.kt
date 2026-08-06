package com.android.feature.auth.ui.splash

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.feature.auth.BuildConfig
import com.android.core.common.AuthTokenProvider
import com.android.core.common.SchoolProvider
import com.android.core.common.push.PushTokenLifecycle
import com.android.core.common.session.SessionRepository
import com.android.core.common.user.GetCurrentUserUseCase
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SplashViewModel(
    private val sessionRepository: SessionRepository,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val pushTokenLifecycle: PushTokenLifecycle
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

                try {
                    Log.d(TAG, "Prefetching current user on splash...")
                    getCurrentUserUseCase().collect { resource ->
                        Log.d(TAG, "Splash prefetch result: $resource")
                    }
                    Log.d(TAG, "Splash prefetch done")
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to refresh current user on splash, continuing", e)
                }

                registerPushToken()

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

    /**
     * Re-registers this device on every relaunch, not only on a fresh login: the FCM token can be
     * reissued while the app is closed, and registration is a delete-then-create on the session's
     * own row, so repeating it costs one call and never leaves a second one behind.
     *
     * Fired on its own coroutine so the splash never waits on Firebase or the network for its first
     * frame, and [NonCancellable] because this ViewModel is cleared the moment splash leaves the
     * graph — well before the POST would have returned.
     */
    private fun registerPushToken() {
        viewModelScope.launch {
            withContext(NonCancellable) { pushTokenLifecycle.onSignedIn() }
        }
    }
}

package com.android.feature.auth.ui.splash

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.SchoolProvider
import com.android.core.common.push.PushTokenLifecycle
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SyncSessionUseCase
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SplashViewModel(
    private val sessionRepository: SessionRepository,
    private val syncSessionUseCase: SyncSessionUseCase,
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
                Log.d(TAG, "Stored session exists: ${!localToken.isNullOrEmpty()}")

                if (localToken.isNullOrEmpty()) {
                    Log.d(TAG, "No stored session, navigating to school selection")
                    // Also clears a plaintext token left by a pre-SG-4 build.
                    sessionRepository.clearSession()
                    _splashState.value = SplashState.NavigateToSchoolSelection
                    return@launch
                }

                val savedBaseUrl = sessionRepository.getBaseUrl()
                Log.d(TAG, "Saved BASE_URL: $savedBaseUrl")
                if (savedBaseUrl.isNullOrEmpty()) {
                    Log.d(TAG, "No saved BASE_URL, navigating to school selection")
                    sessionRepository.clearSession()
                    _splashState.value = SplashState.NavigateToSchoolSelection
                    return@launch
                }

                // AuthInterceptor fetches (and refreshes) the access token on the first request; only the host needs restoring.
                SchoolProvider.setCurrentBaseUrl(savedBaseUrl)

                try {
                    Log.d(TAG, "Reading the current user on splash...")
                    val result = syncSessionUseCase()
                    Log.d(TAG, "Splash sync result: $result")
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to refresh current user on splash, continuing", e)
                }

                registerPushToken()

                Log.d(TAG, "Session restored, navigating to HOME")
                _splashState.value = SplashState.NavigateToHome

            } catch (e: Exception) {
                Log.e(TAG, "Error checking session: ${e.message}")
                _splashState.value = SplashState.NavigateToSchoolSelection
            }
        }
    }

    /**
     * Re-register on every relaunch: the FCM token can be reissued while closed; registration is delete-then-create.
     * NonCancellable because the ViewModel is cleared when splash leaves the graph.
     */
    private fun registerPushToken() {
        viewModelScope.launch {
            withContext(NonCancellable) { pushTokenLifecycle.onSignedIn() }
        }
    }
}

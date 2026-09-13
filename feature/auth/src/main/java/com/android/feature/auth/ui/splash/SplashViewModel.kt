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

    /**
     * Decides where a launch goes: Home with a session that names a server, the school picker
     * without one.
     *
     * Both flavors take the same route (AND-130). This used to send a development build straight to
     * Login after seeding [SchoolProvider] with the staging host, which meant the picker was
     * production-only and never exercised in the flavor it is developed in. The flavor now decides
     * only *which* schools the picker lists, not whether it is shown.
     */
    fun checkSession() {
        viewModelScope.launch {
            _splashState.value = SplashState.Loading

            try {
                val localToken = sessionRepository.getToken()
                Log.d(TAG, "Stored session exists: ${!localToken.isNullOrEmpty()}")

                if (localToken.isNullOrEmpty()) {
                    Log.d(TAG, "No stored session, navigating to school selection")
                    // Also clears what a pre-SG-4 build left in preferences — a plaintext session
                    // token this app can no longer use, on the first launch after the update.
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

                // Restore the host every request is rewritten to. The access token needs no
                // restoring: AuthInterceptor asks the token store for it on the first request, and
                // refreshes it there if the night was long enough for it to expire.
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

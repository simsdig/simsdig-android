package com.android.feature.auth.ui.login

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.push.PushTokenLifecycle
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.GetSessionUseCase
import com.android.core.common.session.SignInWithGoogleUseCase
import com.android.core.common.user.GetCurrentUserUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update

class LoginViewModel(
    private val getSessionUseCase: GetSessionUseCase,
    private val sessionRepository: SessionRepository,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val signInWithGoogleUseCase: SignInWithGoogleUseCase,
    private val pushTokenLifecycle: PushTokenLifecycle
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LoginEffect>()
    val effect = _effect.receiveAsFlow()

    companion object {
        private const val TAG = "LoginViewModel"

        // The tag the three Google sign-in stages share, so `adb logcat -s GoogleSignIn` on a
        // productionDebug build follows one attempt from Credential Manager through the exchange to
        // the session fetch, and names the stage that broke (AND-101).
        private const val GOOGLE_TAG = "GoogleSignIn"
        private const val GOOGLE_STAGE = "[3/3 session]"

        private const val MAX_SESSION_RETRIES = 3
        private const val INITIAL_RETRY_DELAY_MS = 1000L
    }

    fun onTokenReceived(token: String) {
        saveSessionAndNavigate(token)
    }

    /**
     * Native Google sign-in: exchange the Google ID token for a Core bearer (cookieless call), then
     * reuse the standard token → get-session → save-session → navigate flow.
     */
    fun onGoogleIdTokenReceived(idToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = signInWithGoogleUseCase(idToken)) {
                is Resource.Success -> {
                    val bearer = result.data
                    if (bearer.isNullOrBlank()) {
                        Log.w(GOOGLE_TAG, "$GOOGLE_STAGE the exchange succeeded with an empty bearer")
                        _uiState.update { it.copy(isLoading = false, errorMessage = "Token tidak valid") }
                    } else {
                        saveSessionAndNavigate(bearer, viaGoogle = true)
                    }
                }
                is Resource.Error -> {
                    // The exchange itself already logged the status and body it failed on.
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
                else -> {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    /** Surfaces a Credential Manager error (e.g. no Google account) coming from the UI layer. */
    fun showError(message: String) {
        _uiState.update { it.copy(isLoading = false, errorMessage = message) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    /**
     * [viaGoogle] only decides whether this stage also reports itself under the shared
     * `GoogleSignIn` tag — the flow is identical for a WebView login, which has no such stage to
     * pin a failure to.
     */
    private fun saveSessionAndNavigate(token: String, viaGoogle: Boolean = false) {
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isLoading = true) }

                // No base url is written here, in either flavor (AND-130). The school picker is now
                // the only place that names a server, and it saves the picked domain before this
                // screen is ever reached — a development build that seeded staging from
                // BuildConfig.STAGING_BASE_URL would silently overwrite that choice.

                // Persist the token before get-session so AuthInterceptor attaches
                // "Authorization: Bearer" — required for the cookieless Google sign-in path (no
                // session cookie); harmless for the WebView path (cookie already carries the session).
                withContext(NonCancellable) {
                    sessionRepository.saveToken(token)
                }

                Log.d(TAG, "Token saved, fetching session...")

                val result = getSessionWithRetry()

                when (result) {
                    is Resource.Success -> {
                        val sessionResp = result.data
                        Log.d(TAG, "Session fetched successfully for user: ${sessionResp?.user?.name}")
                        if (viaGoogle) Log.d(GOOGLE_TAG, "$GOOGLE_STAGE session fetched, sign-in complete")

                        withContext(NonCancellable) {
                            sessionRepository.saveSession(
                                token = token,
                                userId = sessionResp?.user?.id,
                                userName = sessionResp?.user?.name,
                                userEmail = sessionResp?.user?.email,
                                userProfile = sessionResp?.user?.image,
                            )

                            sessionResp?.user?.permissions?.filterNotNull()?.let {
                                sessionRepository.savePermissions(it)
                            }
                            sessionResp?.user?.roles?.filterNotNull()?.let {
                                sessionRepository.saveRoles(it)
                            }
                        }

                        // Eager-load user type before navigating so screens like
                        // LetterCreate see a populated UserType instead of UNKNOWN.
                        try {
                            Log.d(TAG, "Prefetching current user before NavigateToHome...")
                            getCurrentUserUseCase().collect { resource ->
                                Log.d(TAG, "Prefetch result: $resource")
                            }
                            Log.d(TAG, "Prefetch done, navigating to Home")
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to prefetch current user, continuing", e)
                        }

                        registerPushToken()

                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isLoggedIn = true,
                                sessionToken = token,
                                errorMessage = null
                            )
                        }
                        _effect.trySend(LoginEffect.NavigateToHome)
                    }
                    is Resource.Error -> {
                        // A bearer that the exchange just minted but get-session will not accept —
                        // worth naming, because it fails after the sign-in looked like it worked.
                        if (viaGoogle) {
                            Log.w(GOOGLE_TAG, "$GOOGLE_STAGE get-session rejected a fresh bearer: ${result.message}")
                        }
                        withContext(NonCancellable) {
                            sessionRepository.clearSession()
                        }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isLoggedIn = false,
                                errorMessage = "Gagal memuat sesi: ${result.message}"
                            )
                        }
                    }
                    else -> {
                        _uiState.update { it.copy(isLoading = false) }
                    }
                }

            } catch (e: CancellationException) {
                saveTokenSafely(token)
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error during login", e)
                if (viaGoogle) Log.e(GOOGLE_TAG, "$GOOGLE_STAGE threw before the session was saved", e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Gagal menyimpan sesi: ${e.message}"
                    )
                }
            }
        }
    }

    /**
     * Hands this device's FCM token to the backend now that the session is confirmed (AND-97).
     * Fired on its own coroutine so the user is not held on the login screen while Firebase answers,
     * and [NonCancellable] so it survives this ViewModel being cleared by the navigation that
     * follows immediately after.
     */
    private fun registerPushToken() {
        viewModelScope.launch {
            withContext(NonCancellable) { pushTokenLifecycle.onSignedIn() }
        }
    }

    private suspend fun getSessionWithRetry(): Resource<com.android.core.common.session.model.SessionResp> {
        var lastResult: Resource<com.android.core.common.session.model.SessionResp> = Resource.Error("Unknown error")
        var retryDelay = INITIAL_RETRY_DELAY_MS

        repeat(MAX_SESSION_RETRIES) { attempt ->
            lastResult = getSessionUseCase()
            if (lastResult is Resource.Success) return lastResult

            if (attempt < MAX_SESSION_RETRIES - 1) {
                Log.w(TAG, "getSession attempt ${attempt + 1} failed, retrying in ${retryDelay}ms...")
                delay(retryDelay)
                retryDelay *= 2
            }
        }

        return lastResult
    }

    private suspend fun saveTokenSafely(token: String) {
        try {
            withContext(NonCancellable) {
                sessionRepository.saveToken(token)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error saving token", e)
        }
    }
}

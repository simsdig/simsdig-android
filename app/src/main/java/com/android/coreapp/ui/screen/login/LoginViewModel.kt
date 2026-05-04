package com.android.coreapp.ui.screen.login

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.coreapp.BuildConfig
import com.android.domain.common.SchoolProvider
import com.android.domain.common.Resource
import com.android.domain.repository.SessionRepository
import com.android.domain.usecase.auth.GetSessionUseCase
import com.android.domain.usecase.user.GetCurrentUserUseCase
import kotlinx.coroutines.flow.collect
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
    private val getCurrentUserUseCase: GetCurrentUserUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LoginEffect>()
    val effect = _effect.receiveAsFlow()

    companion object {
        private const val TAG = "LoginViewModel"
        private const val MAX_SESSION_RETRIES = 3
        private const val INITIAL_RETRY_DELAY_MS = 1000L
    }

    fun onEvent(event: LoginEvent) {
        when (event) {
            is LoginEvent.OnTokenReceived -> {
                saveSessionAndNavigate(event.token)
            }
            is LoginEvent.ClearError -> {
                _uiState.update { it.copy(errorMessage = null) }
            }
        }
    }

    private fun saveSessionAndNavigate(token: String) {
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isLoading = true) }

                // Save base URL for development flavor before fetching session
                if (BuildConfig.IS_DEVELOPMENT) {
                    withContext(NonCancellable) {
                        sessionRepository.saveBaseUrl(BuildConfig.STAGING_BASE_URL)
                    }
                }

                Log.d(TAG, "Token saved, fetching session...")

                val result = getSessionWithRetry()

                when (result) {
                    is Resource.Success -> {
                        val sessionResp = result.data
                        Log.d(TAG, "Session fetched successfully for user: ${sessionResp?.user?.name}")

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
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Gagal menyimpan sesi: ${e.message}"
                    )
                }
            }
        }
    }

    private suspend fun getSessionWithRetry(): Resource<com.android.domain.model.session.SessionResp> {
        var lastResult: Resource<com.android.domain.model.session.SessionResp> = Resource.Error("Unknown error")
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

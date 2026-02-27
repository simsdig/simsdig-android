package com.android.coreapp.ui.screen.login

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.domain.common.Resource
import com.android.domain.repository.SessionRepository
import com.android.domain.usecase.auth.GetSessionUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update

class LoginViewModel(
    private val getSessionUseCase: GetSessionUseCase,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LoginEffect>()
    val effect = _effect.receiveAsFlow()

    companion object {
        private const val TAG = "LoginViewModel"
    }

    fun onEvent(event: LoginEvent) {
        when (event) {
            is LoginEvent.OnSessionReceived -> {
                saveSession(event.token, event.sessionData)
            }
            is LoginEvent.ClearError -> {
                _uiState.update { it.copy(errorMessage = null) }
            }
        }
    }

    private fun saveSession(token: String, sessionData: String?) {
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isLoading = true) }
                sessionRepository.saveToken(token)

                when (val result = getSessionUseCase()) {
                    is Resource.Success -> handleSessionSuccess(token, sessionData, result.data)
                    is Resource.Error -> handleSessionFallback(token, sessionData)
                    else -> Log.d(TAG, "getSession loading...")
                }
            } catch (e: CancellationException) {
                saveTokenSafely(token)
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save session: ${e.message}")
                handleSessionError(token, e)
            }
        }
    }

    private suspend fun handleSessionSuccess(
        token: String,
        sessionData: String?,
        session: com.android.domain.model.session.SessionResp?
    ) {
        withContext(NonCancellable) {
            sessionRepository.saveSession(
                token = token,
                sessionData = sessionData,
                userId = session?.user?.id,
                userName = session?.user?.name,
                userEmail = session?.user?.email,
                userProfile = session?.user?.image,
            )
        }

        _uiState.update {
            it.copy(
                isLoading = false,
                isLoggedIn = true,
                sessionToken = token,
                sessionData = sessionData,
                userName = session?.user?.name,
                userEmail = session?.user?.email,
                errorMessage = null
            )
        }
        _effect.send(LoginEffect.NavigateToHome)
    }

    private suspend fun handleSessionFallback(token: String, sessionData: String?) {
        withContext(NonCancellable) {
            sessionRepository.saveSession(token = token, sessionData = sessionData)
        }

        _uiState.update {
            it.copy(
                isLoading = false,
                isLoggedIn = true,
                sessionToken = token,
                sessionData = sessionData,
                errorMessage = null
            )
        }
        _effect.send(LoginEffect.NavigateToHome)
    }

    private suspend fun handleSessionError(token: String, error: Exception) {
        try {
            saveTokenSafely(token)

            _uiState.update {
                it.copy(
                    isLoading = false,
                    isLoggedIn = true,
                    sessionToken = token,
                    errorMessage = null
                )
            }
            _effect.send(LoginEffect.NavigateToHome)
        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "Failed to save session: ${error.message}"
                )
            }
        }
    }

    private suspend fun saveTokenSafely(token: String) {
        try {
            withContext(NonCancellable) {
                sessionRepository.saveToken(token)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save token in cleanup: ${e.message}")
        }
    }
}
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

                withContext(NonCancellable) {
                    sessionRepository.saveToken(token)
                }

                when (val result = getSessionUseCase()) {
                    is Resource.Success -> {
                        val sessionResp = result.data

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
                    }
                    is Resource.Error -> {
                        withContext(NonCancellable) {
                            sessionRepository.saveSession(token = token)
                        }
                    }
                    else -> {}
                }

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = true,
                        sessionToken = token,
                        errorMessage = null
                    )
                }
                _effect.send(LoginEffect.NavigateToHome)

            } catch (e: CancellationException) {
                saveTokenSafely(token)
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Gagal menyimpan sesi: ${e.message}"
                    )
                }
            }
        }
    }

    private suspend fun saveTokenSafely(token: String) {
        try {
            withContext(NonCancellable) {
                sessionRepository.saveToken(token)
            }
        } catch (e: Exception) {
            Log.e("LoginViewModel", "Error saving token", e)
        }
    }
}
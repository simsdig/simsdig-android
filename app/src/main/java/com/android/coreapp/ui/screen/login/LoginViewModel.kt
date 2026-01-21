package com.android.coreapp.ui.screen.login

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.data.source.local.datastore.AuthPreferences
import com.android.data.utils.AuthTokenProvider
import com.android.domain.common.Resource
import com.android.domain.usecase.auth.GetSessionUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update

class LoginViewModel(
    private val getSessionUseCase: GetSessionUseCase,
    private val authPreferences: AuthPreferences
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

                AuthTokenProvider.setToken(token)

                when (val result = getSessionUseCase.invoke()) {
                    is Resource.Success -> {
                        val session = result.data

                        withContext(NonCancellable) {
                            authPreferences.saveSession(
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
                    is Resource.Error -> {
                        Log.e(TAG, "getSession failed: ${result.message}")
                        Log.e(TAG, "Failed to save session: ${result.data}")

                        withContext(NonCancellable) {
                            authPreferences.saveSession(
                                token = token,
                                sessionData = sessionData
                            )
                        }

                        _uiState.update { 
                            it.copy(
                                isLoading = false,
                                isLoggedIn = true, // Still consider logged in even if profile fetch failed?
                                sessionToken = token,
                                sessionData = sessionData,
                                errorMessage = null
                            )
                        }
                        
                        Log.d(TAG, "Token saved (without full session), navigating to HomeScreen")
                        _effect.send(LoginEffect.NavigateToHome)
                    }
                    else -> {
                        Log.d(TAG, "getSession loading...")
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) {
                    try {
                        withContext(NonCancellable) {
                            authPreferences.saveToken(token)
                            AuthTokenProvider.setToken(token)
                        }
                    } catch (e2: Exception) {
                        Log.e(TAG, "Failed to save token in cleanup: ${e2.message}")
                    }
                    throw e
                }

                Log.e(TAG, "Failed to save session: ${e.message}")

                // Try to save at least the token
                try {
                    withContext(NonCancellable) {
                        authPreferences.saveToken(token)
                        AuthTokenProvider.setToken(token)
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
                } catch (e2: Exception) {
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            errorMessage = "Failed to save session: ${e.message}"
                        )
                    }
                }
            }
        }
    }
}
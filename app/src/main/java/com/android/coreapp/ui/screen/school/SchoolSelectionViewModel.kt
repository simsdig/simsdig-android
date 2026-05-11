package com.android.coreapp.ui.screen.school

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.coreapp.R
import com.android.domain.common.SchoolProvider
import com.android.domain.common.Resource
import com.android.domain.repository.SessionRepository
import com.android.domain.usecase.auth.GetSessionUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SchoolSelectionViewModel(
    private val getSessionUseCase: GetSessionUseCase,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SchoolSelectionUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<SchoolSelectionEffect>()
    val effect = _effect.receiveAsFlow()

    companion object {
        private const val TAG = "SchoolSelectionVM"
        private const val MAX_SESSION_RETRIES = 3
        private const val INITIAL_RETRY_DELAY_MS = 1000L
    }

    init {
        loadSchools()
    }

    private fun loadSchools() {
        val schools = listOf(
            SchoolUiModel(
                id = "sman1samarinda",
                name = "SMAN 1 Samarinda",
                domain = "https://sims.sman1samarinda.sch.id/",
                logoResId = R.drawable.logo_smansa
            )
        )
        _uiState.update { it.copy(schools = schools) }
    }

    fun onEvent(event: SchoolSelectionEvent) {
        when (event) {
            is SchoolSelectionEvent.OnOpenSchoolList -> {
                _uiState.update { it.copy(showSchoolListSheet = true, searchQuery = "") }
            }
            is SchoolSelectionEvent.OnCloseSchoolList -> {
                _uiState.update { it.copy(showSchoolListSheet = false, searchQuery = "") }
            }
            is SchoolSelectionEvent.OnSchoolSelected -> {
                _uiState.update {
                    it.copy(selectedSchool = event.school, showSchoolListSheet = false, searchQuery = "")
                }
            }
            is SchoolSelectionEvent.OnSearchQueryChanged -> {
                _uiState.update { it.copy(searchQuery = event.query) }
            }
            is SchoolSelectionEvent.OnContinueClicked -> openLoginSheet()
            is SchoolSelectionEvent.OnLoginDismissed -> dismissLogin()
            is SchoolSelectionEvent.OnTokenReceived -> saveSessionAndNavigate(event.token)
            is SchoolSelectionEvent.ClearError -> _uiState.update { it.copy(errorMessage = null) }
        }
    }

    private fun openLoginSheet() {
        val school = _uiState.value.selectedSchool ?: return
        SchoolProvider.setCurrentBaseUrl(school.domain)
        _uiState.update {
            it.copy(
                showLoginSheet = true,
                loginSheetOpenedAtElapsedMs = SystemClock.elapsedRealtime()
            )
        }
    }

    private fun dismissLogin() {
        SchoolProvider.setCurrentBaseUrl(null)
        _uiState.update {
            it.copy(showLoginSheet = false, loginSheetOpenedAtElapsedMs = null)
        }
    }

    private fun saveSessionAndNavigate(token: String) {
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isLoading = true) }

                val selectedSchool = _uiState.value.selectedSchool
                    ?: run {
                        _uiState.update { it.copy(isLoading = false, errorMessage = "Sekolah tidak dipilih") }
                        return@launch
                    }

                withContext(NonCancellable) {
                    sessionRepository.saveToken(token)
                    sessionRepository.saveBaseUrl(selectedSchool.domain)
                }

                val result = getSessionWithRetry()

                when (result) {
                    is Resource.Success -> {
                        val sessionResp = result.data
                        Log.d(TAG, "Session fetched for: ${sessionResp?.user?.name}")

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

                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isLoggedIn = true,
                                showLoginSheet = false,
                                loginSheetOpenedAtElapsedMs = null,
                                errorMessage = null
                            )
                        }
                        _effect.trySend(SchoolSelectionEffect.NavigateToHome)
                    }
                    is Resource.Error -> {
                        withContext(NonCancellable) {
                            sessionRepository.clearSession()
                            SchoolProvider.setCurrentBaseUrl(null)
                        }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                showLoginSheet = false,
                                loginSheetOpenedAtElapsedMs = null,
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

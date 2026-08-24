package com.android.feature.auth.ui.school

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.feature.auth.BuildConfig
import com.android.feature.auth.R
import com.android.core.common.SchoolProvider
import com.android.core.common.Resource
import com.android.core.common.push.PushTokenLifecycle
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.GetSessionUseCase
import com.android.core.common.session.SignInWithGoogleUseCase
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
    private val sessionRepository: SessionRepository,
    private val signInWithGoogleUseCase: SignInWithGoogleUseCase,
    private val pushTokenLifecycle: PushTokenLifecycle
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

    /**
     * The schools this build may sign into — never the production server on a development build,
     * and never a non-production server on `com.simsdig.app` (AND-130).
     *
     * The list used to hold staging *and* production regardless of flavor, so every user of
     * `com.simsdig.app` on Play was offered "STAGING - SMAN 1 Samarinda" and could sign into the
     * staging server by accident.
     *
     * Development offers staging and a LAN Core server, both of which `DynamicBaseUrlInterceptor`
     * can actually reach: it rewrites the request host to whichever one is picked here. Production
     * is not offered, and adding it would only name a server this build must not sign into.
     */
    private fun loadSchools() {
        val schools = if (BuildConfig.IS_DEVELOPMENT) {
            listOf(
                SchoolUiModel(
                    id = "sman1samarinda-staging",
                    name = "STAGING - SMAN 1 Samarinda",
                    // From BuildConfig, not a literal: this is the same host the development
                    // BASE_URL points at, and two copies of it would eventually disagree.
                    domain = BuildConfig.STAGING_BASE_URL,
                    logoResId = R.drawable.simsdig_logo
                ),
                SchoolUiModel(
                    id = "sman1samarinda-local",
                    name = "LOKAL - SMAN 1 Samarinda",
                    // A Core instance on the LAN. Plain http, so it only resolves on a development
                    // build, which is the only flavor that opts into cleartext traffic.
                    domain = BuildConfig.LOCAL_BASE_URL,
                    logoResId = R.drawable.simsdig_logo
                )
            )
        } else {
            listOf(
                SchoolUiModel(
                    id = "sman1samarinda",
                    name = "SMAN 1 Samarinda",
                    domain = "https://sims.sman1samarinda.sch.id/",
                    logoResId = R.drawable.logo_smansa
                )
            )
        }
        _uiState.update { it.copy(schools = schools) }
    }

    fun openSchoolList() {
        _uiState.update { it.copy(showSchoolListSheet = true, searchQuery = "") }
    }

    fun closeSchoolList() {
        _uiState.update { it.copy(showSchoolListSheet = false, searchQuery = "") }
    }

    fun selectSchool(school: SchoolUiModel) {
        _uiState.update {
            it.copy(selectedSchool = school, showSchoolListSheet = false, searchQuery = "")
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onContinueClicked() = openLoginSheet()

    fun onTokenReceived(token: String) = saveSessionAndNavigate(token)

    /**
     * Native Google sign-in from the picker, in both flavors. Requires a school to be selected so its domain
     * can seed [SchoolProvider] before the cookieless exchange (DynamicBaseUrlInterceptor rewrites
     * the request host from it). On success reuses [saveSessionAndNavigate].
     */
    fun onGoogleIdTokenReceived(idToken: String) {
        val school = _uiState.value.selectedSchool
        if (school == null) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "Sekolah tidak dipilih") }
            return
        }
        SchoolProvider.setCurrentBaseUrl(school.domain)
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = signInWithGoogleUseCase(idToken)) {
                is Resource.Success -> {
                    val bearer = result.data
                    if (bearer.isNullOrBlank()) {
                        SchoolProvider.setCurrentBaseUrl(null)
                        _uiState.update { it.copy(isLoading = false, errorMessage = "Token tidak valid") }
                    } else {
                        saveSessionAndNavigate(bearer)
                    }
                }
                is Resource.Error -> {
                    SchoolProvider.setCurrentBaseUrl(null)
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

    private fun openLoginSheet() {
        val school = _uiState.value.selectedSchool ?: return
        SchoolProvider.setCurrentBaseUrl(school.domain)
        _uiState.update { it.copy(showLoginSheet = true) }
    }

    fun dismissLogin() {
        SchoolProvider.setCurrentBaseUrl(null)
        _uiState.update { it.copy(showLoginSheet = false) }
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

                        registerPushToken()

                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isLoggedIn = true,
                                showLoginSheet = false,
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

    /**
     * Hands this device's FCM token to the backend now that the session is confirmed (AND-97).
     * Fired on its own coroutine so the sign-in sheet is not held open while Firebase answers, and
     * [NonCancellable] so it survives this ViewModel being cleared by the navigation that follows.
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

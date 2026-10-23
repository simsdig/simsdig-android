package com.android.feature.auth.ui.school

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.feature.auth.BuildConfig
import com.android.core.common.SchoolProvider
import com.android.core.common.Resource
import com.android.core.common.oauth.CompleteSignInUseCase
import com.android.core.common.oauth.OAuthCallbackSource
import com.android.core.common.oauth.SignInOutcome
import com.android.core.common.oauth.StartSignInUseCase
import com.android.core.common.schools.GetSchoolsUseCase
import com.android.core.common.schools.School
import com.android.core.common.push.PushTokenLifecycle
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SyncSessionUseCase
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The code from the App Link is worthless without this device's verifier; tokens never leave TokenStore. */
class SchoolSelectionViewModel(
    private val getSchoolsUseCase: GetSchoolsUseCase,
    private val startSignInUseCase: StartSignInUseCase,
    private val completeSignInUseCase: CompleteSignInUseCase,
    private val syncSessionUseCase: SyncSessionUseCase,
    private val sessionRepository: SessionRepository,
    private val callbacks: OAuthCallbackSource,
    private val pushTokenLifecycle: PushTokenLifecycle
) : ViewModel() {

    private val _uiState = MutableStateFlow(SchoolSelectionUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<SchoolSelectionEffect>()
    val effect = _effect.receiveAsFlow()

    companion object {
        private const val TAG = "SchoolSelectionVM"
    }

    init {
        loadSchools()
        awaitCallback()
    }

    /** Development does not read the central list: it names production servers (AND-130). The flavor decides the list for debug and release alike. */
    private fun loadSchools() {
        viewModelScope.launch {
            if (BuildConfig.IS_DEVELOPMENT) {
                showSchools(buildTimeSchools())
                return@launch
            }

            _uiState.update { it.copy(isLoadingSchools = true, schoolsError = null) }

            when (val result = getSchoolsUseCase()) {
                is Resource.Success -> {
                    val schools = result.data.orEmpty().map(School::toUiModel)
                    if (schools.isEmpty()) {
                        _uiState.update {
                            it.copy(
                                isLoadingSchools = false,
                                schoolsError = "Belum ada sekolah yang terdaftar",
                            )
                        }
                    } else {
                        showSchools(schools)
                    }
                }
                is Resource.Error -> {
                    Log.w(TAG, "Could not load the school list: ${result.message}")
                    _uiState.update {
                        it.copy(
                            isLoadingSchools = false,
                            schoolsError = result.message ?: "Gagal memuat daftar sekolah",
                        )
                    }
                }
                else -> _uiState.update { it.copy(isLoadingSchools = false) }
            }
        }
    }

    fun retryLoadSchools() {
        if (_uiState.value.isLoadingSchools) return
        loadSchools()
    }

    /** Preselects by base URL, not name (the URL is what the app talks to); a choice already made wins so a retry doesn't move the selection. */
    private suspend fun showSchools(schools: List<SchoolUiModel>) {
        val lastBaseUrl = runCatching { sessionRepository.getBaseUrl() }.getOrNull()
        val remembered = schools.firstOrNull { it.baseUrl == lastBaseUrl }

        _uiState.update {
            it.copy(
                schools = schools,
                isLoadingSchools = false,
                schoolsError = null,
                selectedSchool = it.selectedSchool ?: remembered,
            )
        }
    }

    private fun buildTimeSchools(): List<SchoolUiModel> = listOf(
        SchoolUiModel(
            npsn = "sman1samarinda-staging",
            name = "STAGING - SMAN 1 Samarinda",
            baseUrl = BuildConfig.STAGING_BASE_URL,
            logoUrl = null,
        ),
        SchoolUiModel(
            npsn = "sman1samarinda-local",
            name = "LOKAL - SMAN 1 Samarinda",
            baseUrl = BuildConfig.LOCAL_BASE_URL,
            logoUrl = null,
        ),
    )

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

    /**
     * Provider is pointed at the school first: reading its discovery document is a request to that host.
     * The spinner stays until the tab is reported open or failed, so a second tap cannot replace the authorization (SG-222).
     */
    fun signIn() {
        val school = _uiState.value.selectedSchool
        if (school == null) {
            _uiState.update { it.copy(errorMessage = "Pilih sekolah dulu untuk masuk") }
            return
        }

        SchoolProvider.setCurrentBaseUrl(school.baseUrl)

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            when (val request = startSignInUseCase(school.baseUrl)) {
                is Resource.Success -> {
                    val handedOver = request.data
                        ?.let { _effect.trySend(SchoolSelectionEffect.OpenSignInPage(it)).isSuccess }
                        ?: false
                    if (!handedOver) _uiState.update { it.copy(isLoading = false) }
                }

                else -> {
                    SchoolProvider.setCurrentBaseUrl(null)
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = request.message ?: "Gagal membuka halaman masuk")
                    }
                }
            }
        }
    }

    fun onSignInPageOpened() {
        _uiState.update { it.copy(isLoading = false) }
    }

    fun showError(message: String) {
        _uiState.update { it.copy(isLoading = false, errorMessage = message) }
    }

    /** Shown once: the screen re-hands it after recomposition and it must not return on rotation. */
    fun showArrivalMessage(message: String) {
        if (arrivalMessageShown) return
        arrivalMessageShown = true
        showError(message)
    }

    private var arrivalMessageShown = false

    /** The channel behind [OAuthCallbackSource] holds the link across process death until this collector exists. */
    private fun awaitCallback() {
        viewModelScope.launch {
            callbacks.links.collect { link -> onCallback(link) }
        }
    }

    private suspend fun onCallback(link: String) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        when (val outcome = completeSignInUseCase(link)) {
            is SignInOutcome.SignedIn -> finishSignIn(outcome.baseUrl)

            is SignInOutcome.Refused -> {
                SchoolProvider.setCurrentBaseUrl(null)
                _uiState.update { it.copy(isLoading = false, errorMessage = outcome.message) }
            }

            is SignInOutcome.Failed -> {
                SchoolProvider.setCurrentBaseUrl(null)
                _uiState.update { it.copy(isLoading = false, errorMessage = outcome.message) }
            }

            SignInOutcome.Ignored -> _uiState.update { it.copy(isLoading = false) }
        }
    }

    /** Identity is best effort: a failed profile call must not discard a session the server has issued. */
    private suspend fun finishSignIn(baseUrl: String) {
        SchoolProvider.setCurrentBaseUrl(baseUrl)

        val synced = withContext(NonCancellable) { syncSessionUseCase() }
        if (synced is Resource.Error) {
            Log.w(TAG, "signed in, but the profile could not be read yet: ${synced.message}")
        }

        registerPushToken()

        _uiState.update { it.copy(isLoading = false, isLoggedIn = true, errorMessage = null) }
        _effect.trySend(SchoolSelectionEffect.NavigateToHome)
    }

    /** Own coroutine and NonCancellable: sign-in is not held open, and it survives the ViewModel being cleared (AND-97). */
    private fun registerPushToken() {
        viewModelScope.launch {
            withContext(NonCancellable) { pushTokenLifecycle.onSignedIn() }
        }
    }
}

private fun School.toUiModel() = SchoolUiModel(
    npsn = npsn,
    name = name,
    baseUrl = baseUrl,
    logoUrl = logoUrl,
)

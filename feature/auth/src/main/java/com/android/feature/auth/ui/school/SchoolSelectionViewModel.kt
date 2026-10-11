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

/**
 * Pick a school, then sign in through the system browser (SG-4).
 *
 * The screen never sees a password. It hands the browser an authorization request and waits for the
 * verified App Link to come back through [OAuthCallbackSource]; what it gets is a one-time code
 * that is worthless without the verifier this device kept, and the tokens it buys never leave
 * [com.android.core.common.oauth.TokenStore].
 */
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

    /**
     * The schools this build may sign into.
     *
     * Production reads them from the central host (SG-4), so a school added there is in the picker
     * on the next launch without an app release. Development deliberately does not: that list names
     * production servers, and offering one to a build that must not sign into it is what AND-130
     * closed. It keeps naming the two servers `DynamicBaseUrlInterceptor` can actually reach — the
     * staging host its `BASE_URL` points at, and a Core server on the LAN.
     *
     * The flavor decides, so both build types follow it: `developmentDebug` and
     * `developmentRelease` sign into staging or the LAN server, `productionDebug` and
     * `productionRelease` into whichever school the directory lists.
     */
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

    /**
     * Loads the list again after it failed — the only way out of an empty picker, and the reason a
     * network error is held in the state instead of being announced once as a toast.
     */
    fun retryLoadSchools() {
        if (_uiState.value.isLoadingSchools) return
        loadSchools()
    }

    /**
     * Publishes the list, preselecting the school this device signed into last.
     *
     * The base URL written at login survives a sign-out (`AuthPreferences.clear` leaves
     * `school_base_url` alone, and neither Profil nor Beranda drops it), so the next user of the
     * same device opens on the same school instead of picking it again. The match is on that URL
     * rather than on a name, because the URL is what the app actually talks to and a school may be
     * renamed on the central host.
     *
     * A choice already made in this session wins: a retry after a failed load must not move the
     * selection out from under the user.
     */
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

    /**
     * The development flavor's own two entries. Both hosts come from `BuildConfig` — the staging one
     * is the same value :core:network's development `BASE_URL` carries, and two copies of it would
     * eventually disagree.
     */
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
            // Plain http, so it only resolves on a development build, which is the only flavor that
            // opts into cleartext traffic.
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
     * Opens the school's own sign-in page in the browser.
     *
     * [SchoolProvider] is pointed at the school first, because reading its discovery document is
     * itself a request to that host. The spinner stays until the screen reports the tab open
     * ([onSignInPageOpened]) or not ([showError]): choosing and binding the browser can take a
     * moment, and a button that is live again meanwhile invites a second tap, whose authorization
     * would replace the one the first tab is about to carry (SG-222). It is dropped as soon as the
     * tab is up, because a user who backs out of the browser must come back to a screen they can
     * use rather than to a spinner that never ends.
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
                    // Nobody will report back on a tab that was never asked for.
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

    /** The browser has the sign-in page, so the user is there now and the button is theirs again. */
    fun onSignInPageOpened() {
        _uiState.update { it.copy(isLoading = false) }
    }

    /** Surfaces an error raised by the UI layer — a device with no browser to sign in with. */
    fun showError(message: String) {
        _uiState.update { it.copy(isLoading = false, errorMessage = message) }
    }

    /**
     * The message this screen was navigated to with — the session-expiry redirect's "Sesi telah
     * berakhir, silakan login kembali". It takes the same line as any other error, but only once:
     * the screen hands it over again after every recomposition of its arguments, and a message
     * the user has already acted past must not come back on a rotation.
     */
    fun showArrivalMessage(message: String) {
        if (arrivalMessageShown) return
        arrivalMessageShown = true
        showError(message)
    }

    private var arrivalMessageShown = false

    /**
     * Waits for the browser to come back.
     *
     * The channel behind [OAuthCallbackSource] is what makes this safe across a process death: the
     * Activity emits the link the moment it arrives, and it is held until this collector exists —
     * which, after Android killed the app behind the browser, is several hundred milliseconds after
     * the picker is on screen again.
     */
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

            // Somebody else's link. Nothing was in flight, or nothing matched — either way the
            // screen goes back to how it was without accusing the user of anything.
            SignInOutcome.Ignored -> _uiState.update { it.copy(isLoading = false) }
        }
    }

    /**
     * The session exists from here on: the school and the tokens are both stored, the school first
     * (see [com.android.core.common.oauth.OAuthSessionManager.signIn]). What is left is pointing this
     * process at it.
     *
     * The identity that follows is best effort. It fills in the name and the avatar the dashboard
     * opens with, but the sign-in is already complete, and a profile call that fails on a flaky
     * connection must not throw away a session the server has issued.
     */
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

    /**
     * Hands this device's FCM token to the backend now that the session is confirmed (AND-97).
     * Fired on its own coroutine so the sign-in is not held open while Firebase answers, and
     * [NonCancellable] so it survives this ViewModel being cleared by the navigation that follows.
     */
    private fun registerPushToken() {
        viewModelScope.launch {
            withContext(NonCancellable) { pushTokenLifecycle.onSignedIn() }
        }
    }
}

/** The picker's row for one listed school; the logo is an address, not a bundled drawable. */
private fun School.toUiModel() = SchoolUiModel(
    npsn = npsn,
    name = name,
    baseUrl = baseUrl,
    logoUrl = logoUrl,
)

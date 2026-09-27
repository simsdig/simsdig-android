package com.android.coreapp.ui.screen.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.designsystem.components.toast.ToastType
import com.android.coreapp.BuildConfig
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.screen.home.whatsnew.WhatsNewContent
import com.android.core.common.Constant
import com.android.core.common.Resource
import com.android.core.common.SchoolProvider
import com.android.core.common.access.Ability
import com.android.core.common.access.Access
import com.android.core.common.access.AccessCatalog
import com.android.core.common.user.model.UserType
import com.android.core.common.session.AuthPreferences
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SyncSessionUseCase
import com.android.core.common.session.SignOutUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.announcement.domain.usecase.GetAnnouncementsUseCase
import com.android.feature.jadwal.domain.model.ScheduleEntry
import com.android.feature.jadwal.domain.usecase.GetSchedulesUseCase
import com.android.feature.jadwal.ui.util.DayOfWeekLabels
import com.android.core.common.settings.GetSchoolSettingsUseCase
import com.android.core.common.user.GetCurrentUserUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

class HomeViewModel(
    private val syncSessionUseCase: SyncSessionUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val sessionRepository: SessionRepository,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getAttendanceConfigUseCase: GetAttendanceConfigUseCase,
    private val getSchoolSettingsUseCase: GetSchoolSettingsUseCase,
    private val getAnnouncementsUseCase: GetAnnouncementsUseCase,
    private val getSchedulesUseCase: GetSchedulesUseCase,
    private val authPreferences: AuthPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<HomeEffect>()
    val effect = _effect.receiveAsFlow()

    private var lastAttendanceFetchTime: Long = 0L


    /**
     * Decides whether this launch owes the user a release note, and remembers where they stand
     * either way.
     *
     * Three things have to be true, and each rules out a case that would otherwise annoy someone:
     *
     *  - **This build has a note.** Presence in [WhatsNewContent] is the marker; versionCode rises
     *    on every pull request here, so "the number went up" is not an announcement.
     *  - **They have run an older build before.** A stored versionCode is the only evidence of that.
     *    Absent, this is a fresh install: record silently and show nothing, because release notes
     *    for a version someone never ran are noise.
     *  - **They have not already closed this one.** Stored code below the current one, so a user who
     *    skips a release entirely (166 straight to 170) is greeted by 170's note, not by 167's.
     *
     * Called from [syncSession] once the session has actually been validated, never merely
     * because Beranda composed - see the comment there.
     */
    private fun checkWhatsNew() {
        viewModelScope.launch {
            val seenVersion = authPreferences.getWhatsNewSeenVersion()
            val currentVersion = BuildConfig.VERSION_CODE

            if (seenVersion == null) {
                // Fresh install. Claim the current version so the *next* update is an update.
                authPreferences.saveWhatsNewSeenVersion(currentVersion)
                return@launch
            }

            if (seenVersion >= currentVersion) return@launch

            val release = WhatsNewContent.current()
            if (release == null) {
                // Nothing to announce for this build, but they are on it now - move the marker so a
                // later release does not replay every note between here and there.
                authPreferences.saveWhatsNewSeenVersion(currentVersion)
                return@launch
            }

            _uiState.update { it.copy(whatsNew = release) }
        }
    }

    /**
     * A permission a home widget's destination needs, and the feature name to name in the toast.
     * [exact] ignores the manage wildcard, for a destination only the literal grant may open.
     */
    private data class WidgetGate(val access: Access, val label: String, val exact: Boolean = false)

    companion object {
        private const val TAG = "HomeViewModel"
        private const val ATTENDANCE_CACHE_DURATION_MS = 30_000L

        // Jadwal is deliberately absent: GET /api/schedules has no ability gate, so any signed-in
        // user may open it.
        private val WIDGET_GATES = mapOf(
            Screen.Attendance.route to WidgetGate(AccessCatalog.submitAttendance, "Presensi", exact = true)
        )
    }

    init {
        observeAbility()
        observeUserProfile()
        loadUserData()
        syncSession()
        loadTodayAttendance()
        loadTodaySchedule()
        loadSchoolSettings()
        loadAnnouncements()
    }

    fun onResume() {
        val now = System.currentTimeMillis()
        if (now - lastAttendanceFetchTime > ATTENDANCE_CACHE_DURATION_MS) {
            loadTodayAttendance()
        }
    }

    /**
     * Keeps the attendance widget in step with the permission list, which `syncSession` refreshes
     * on every visit — so a grant revoked on the web disappears here without a re-login. The
     * schedule widget needs no permission (the endpoint has none), so it always shows.
     */
    private fun observeAbility() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                _uiState.update {
                    // Literal, like the tile: manage:attendance and manage:all do not owe
                    // attendance (KB SG-A-12, Pelaku).
                    it.copy(canSubmitAttendance = ability.canExactly(AccessCatalog.submitAttendance))
                }
            }
        }
    }

    /**
     * The avatar is the one piece of user data another screen writes while this one is alive: the
     * edit form uploads a new photo and stores the URL it got back. Reading it once (in
     * [loadUserData], or from the session below) left home showing the old photo whenever that
     * write landed after the read, so it is observed rather than fetched — this is the only writer
     * of `userProfile` in the state.
     */
    private fun observeUserProfile() {
        viewModelScope.launch {
            sessionRepository.getUserProfileFlow().collect { path ->
                _uiState.update {
                    it.copy(userProfile = path?.let { stored -> Constant.getAssetUrl(stored) })
                }
            }
        }
    }

    private fun syncSession() {
        viewModelScope.launch {
            val isSessionValid = validateSession()
            if (isSessionValid) {
                getDataCurrentUser()
                // Only once the session is known good. Reaching Beranda is not the same as
                // being signed in: a dead session still composes this screen for as long as
                // it takes to be bounced to login, and marking the release seen there would
                // spend the note on someone who never saw it.
                checkWhatsNew()
            }
        }
    }

    /**
     * Confirms the session is still good and refreshes what the reader is allowed to see.
     *
     * Asks `GET api/users/me` and `GET api/users/me/session` through [SyncSessionUseCase] rather
     * than `/api/auth/get-session`, which answers 401 to an OAuth access token since SG-4. The use
     * case is what writes the identity and the permission list; this only reflects the answer on
     * the screen.
     */
    private suspend fun validateSession(): Boolean {
        _uiState.update { it.copy(isLoading = true) }

        return try {
            when (val result = syncSessionUseCase()) {
                is Resource.Success -> {
                    result.data?.user?.let { user ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isSessionValid = true,
                                userName = user.name.ifBlank { _uiState.value.userName },
                                userEmail = user.email.ifBlank { _uiState.value.userEmail }
                                // userProfile is not set here: the use case stores the image, and
                                // observeUserProfile picks it up from there.
                            )
                        }
                    }
                    true
                }
                is Resource.Error -> {
                    val hasToken = !sessionRepository.getToken().isNullOrEmpty()
                    if (hasToken) {
                        Log.w(TAG, "Session validation failed but token exists: ${result.message}")
                        _uiState.update { it.copy(isLoading = false) }
                    } else {
                        Log.e(TAG, "Session invalid and no token: ${result.message}")
                        handleSessionExpired()
                    }
                    hasToken
                }
                else -> false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Session check failed: ${e.message}")
            val hasToken = !sessionRepository.getToken().isNullOrEmpty()
            if (hasToken) {
                Log.w(TAG, "Exception during validation but token exists — proceeding")
                _uiState.update { it.copy(isLoading = false) }
            } else {
                handleSessionExpired()
            }
            hasToken
        }
    }

    fun onEvent(event: HomeEvent) {
        when (event) {
            is HomeEvent.LoadUserData -> loadUserData()
            is HomeEvent.Refresh -> refreshAll()
            is HomeEvent.LoadAttendanceStatus -> loadTodayAttendance(forceRefresh = true)
            is HomeEvent.OnLogoutClick -> logout()
            is HomeEvent.OnSettingsClick -> {
                viewModelScope.launch {
                    _effect.trySend(HomeEffect.NavigateToTab(Screen.Profile.route))
                }
            }
            is HomeEvent.OnMenuClick -> {
                viewModelScope.launch {
                    // The two home widgets navigate straight to their routes, bypassing
                    // MenuGridSection's tile filter — re-check here so a user without the
                    // permission gets a toast instead of a screen the API will 403.
                    WIDGET_GATES[event.route]?.let { gate ->
                        val ability = Ability.from(sessionRepository.getPermissions())
                        val allowed = if (gate.exact) ability.canExactly(gate.access) else ability.can(gate.access)
                        if (!allowed) {
                            _effect.trySend(
                                HomeEffect.ShowToast(
                                    "Anda tidak memiliki akses ke fitur ${gate.label}",
                                    ToastType.WARNING
                                )
                            )
                            return@launch
                        }
                    }
                    _effect.trySend(HomeEffect.NavigateTo(event.route))
                }
            }
            is HomeEvent.OnFeatureComingSoon -> {
                viewModelScope.launch {
                    _effect.trySend(HomeEffect.ShowToast("Fitur Segera Hadir", ToastType.INFO))
                }
            }
            is HomeEvent.ToggleUpdateDetail -> {
                _uiState.update { it.copy(isUpdateDetailVisible = event.isVisible) }
            }
            is HomeEvent.OnAnnouncementClick -> {
                viewModelScope.launch {
                    _effect.trySend(HomeEffect.NavigateTo(Screen.AnnouncementDetail.createRoute(event.slug)))
                }
            }
            is HomeEvent.DismissWhatsNew -> {
                // Written on dismissal rather than on display, so a note the user never actually
                // saw - the app killed while it was opening - is still owed to them next time.
                val release = _uiState.value.whatsNew ?: return
                _uiState.update { it.copy(whatsNew = null) }
                viewModelScope.launch {
                    authPreferences.saveWhatsNewSeenVersion(release.versionCode)
                }
            }
            is HomeEvent.OnSeeAllAnnouncements -> {
                viewModelScope.launch {
                    _effect.trySend(HomeEffect.NavigateToTab(Screen.AnnouncementList.route))
                }
            }
        }
    }

    private fun loadUserData() {
        viewModelScope.launch {
            try {
                val userName = sessionRepository.getCachedUserName() ?: ""
                val userEmail = sessionRepository.getCachedUserEmail() ?: ""
                val userType = UserType.fromString(sessionRepository.getCachedUserType())

                _uiState.update {
                    it.copy(
                        userName = userName,
                        userEmail = userEmail,
                        userType = userType
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load user data: ${e.message}")
            }
        }
    }

    private fun getDataCurrentUser(){
        viewModelScope.launch {
            try {
                getCurrentUserUseCase.invoke().collect { result ->
                    when (result) {
                        is Resource.Success -> {
                            result.data?.let { currentUser ->
                                sessionRepository.saveUserType(currentUser.type.name)
                                _uiState.update { it.copy(userType = currentUser.type) }
                            }
                        }
                        is Resource.Error -> {
                            Log.e(TAG, "Failed to fetch user type: ${result.message}")
                        }
                        else -> {}
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception in getDataCurrentUser: ${e.message}")
            }
        }
    }

    private fun loadTodayAttendance(forceRefresh: Boolean = false) {
        if (!forceRefresh) {
            val now = System.currentTimeMillis()
            if (now - lastAttendanceFetchTime < ATTENDANCE_CACHE_DURATION_MS
                && _uiState.value.todayAttendance != null
            ) {
                return
            }
        }
        viewModelScope.launch { collectTodayAttendance() }
    }

    private suspend fun collectTodayAttendance() {
        getAttendanceConfigUseCase().collect { resource ->
            when (resource) {
                is Resource.Loading -> {
                    _uiState.update { it.copy(isAttendanceLoading = true, attendanceError = null) }
                }
                is Resource.Success -> {
                    lastAttendanceFetchTime = System.currentTimeMillis()
                    _uiState.update {
                        it.copy(
                            isAttendanceLoading = false,
                            todayAttendance = resource.data?.slots?.firstOrNull(),
                            attendanceTimeZone = resource.data?.timeZone,
                            attendanceError = null
                        )
                    }
                }
                is Resource.Error -> {
                    Log.e(TAG, "Failed to load today attendance: ${resource.message}")
                    _uiState.update { it.copy(isAttendanceLoading = false, attendanceError = resource.message) }
                }
                else -> {}
            }
        }
    }

    private fun refreshAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            collectTodayAttendance()
            _uiState.update { it.copy(isRefreshing = false) }
        }
        // Re-syncs permissions/roles too, so access-gated menu tiles reflect a revoked/granted
        // permission immediately instead of only at next login.
        viewModelScope.launch { validateSession() }
        loadUserData()
        loadTodaySchedule(forceRefresh = true)
        loadAnnouncements()
    }

    private fun loadTodaySchedule(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            getSchedulesUseCase(forceRefresh = forceRefresh).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update { it.copy(isScheduleLoading = true) }
                    }
                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(
                                isScheduleLoading = false,
                                todaySchedule = resource.data.orEmpty().todayOnly()
                            )
                        }
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Failed to load today schedule: ${resource.message}")
                        _uiState.update { it.copy(isScheduleLoading = false) }
                    }
                    else -> {}
                }
            }
        }
    }

    /**
     * Filters the caller's own timetable — already narrowed to their class or teaching load by the
     * repository — down to today's periods, sorted by [ScheduleEntry.order]. Core numbers
     * [ScheduleEntry.dayOfWeek] Minggu-first (0..6), java.time numbers it Senin-first (1..7), so
     * both sides go through [DayOfWeekLabels.orderIndex] which normalizes the two.
     */
    private fun List<ScheduleEntry>.todayOnly(): List<ScheduleEntry> {
        val todayIso = LocalDate.now().dayOfWeek.value // 1=Senin..7=Minggu (ISO)
        val todayIndex = DayOfWeekLabels.orderIndex(todayIso)
        return filter { DayOfWeekLabels.orderIndex(it.dayOfWeek) == todayIndex }
            .sortedBy { it.order }
    }

    private fun loadAnnouncements() {
        viewModelScope.launch {
            getAnnouncementsUseCase(page = 1, limit = 5).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update { it.copy(isAnnouncementsLoading = true) }
                    }
                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(
                                isAnnouncementsLoading = false,
                                announcements = resource.data?.take(3) ?: emptyList()
                            )
                        }
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Failed to load announcements: ${resource.message}")
                        _uiState.update { it.copy(isAnnouncementsLoading = false) }
                    }
                    else -> {}
                }
            }
        }
    }

    private fun loadSchoolSettings() {
        viewModelScope.launch {
            getSchoolSettingsUseCase().collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        resource.data?.let { settings ->
                            _uiState.update {
                                it.copy(
                                    appShortName = settings.appShortName.ifEmpty { "SIMSDIG" },
                                    schoolLogoUrl = settings.logoUrl
                                )
                            }
                        }
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Failed to load school settings: ${resource.message}")
                    }
                    else -> {}
                }
            }
        }
    }

    private suspend fun handleSessionExpired() {
        sessionRepository.clearSession()

        _uiState.update { 
            it.copy(
                isLoading = false,
                isSessionValid = false
            )
        }
        _effect.trySend(HomeEffect.NavigateToLogin("Sesi Anda Telah Berakhir"))
    }

    /**
     * Signs out, keeping the school this device signed into (SG-4).
     *
     * `school_base_url` stays on disk so the picker opens on the same school, the way it does after
     * a sign-out from Profil. It is an address rather than a credential, and the session it belonged
     * to is gone by the line above.
     */
    private fun logout() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            try {
                signOutUseCase()

                sessionRepository.clearSession()
                SchoolProvider.setCurrentBaseUrl(null)

                _uiState.update { it.copy(isLoading = false) }
                _effect.trySend(HomeEffect.NavigateToLogin("Berhasil Keluar"))

            } catch (e: Exception) {
                Log.e(TAG, "Logout failed: ${e.message}")
                sessionRepository.clearSession()
                SchoolProvider.setCurrentBaseUrl(null)

                _uiState.update { it.copy(isLoading = false) }
                _effect.trySend(HomeEffect.NavigateToLogin())
            }
        }
    }
}

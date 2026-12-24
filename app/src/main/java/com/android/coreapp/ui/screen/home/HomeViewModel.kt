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
import com.android.coreapp.ui.screen.home.components.schoolZone
import com.android.feature.attendance.data.local.AttendanceOfflineQueueStore
import com.android.feature.attendance.data.local.AttendancePendingPunch
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.announcement.domain.usecase.GetAnnouncementsUseCase
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.entriesOn
import com.android.feature.calendar.domain.usecase.GetMonthEntriesUseCase
import com.android.feature.jadwal.domain.model.ScheduleEntry
import com.android.feature.jadwal.domain.usecase.GetSchedulesUseCase
import com.android.feature.jadwal.ui.util.DayOfWeekLabels
import com.android.feature.violation.domain.usecase.GetOwnViolationPointsUseCase
import com.android.core.common.settings.GetSchoolSettingsUseCase
import com.android.core.common.user.GetCurrentUserUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

class HomeViewModel(
    private val syncSessionUseCase: SyncSessionUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val sessionRepository: SessionRepository,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getAttendanceConfigUseCase: GetAttendanceConfigUseCase,
    private val getSchoolSettingsUseCase: GetSchoolSettingsUseCase,
    private val getAnnouncementsUseCase: GetAnnouncementsUseCase,
    private val getSchedulesUseCase: GetSchedulesUseCase,
    private val authPreferences: AuthPreferences,
    private val getMonthEntriesUseCase: GetMonthEntriesUseCase,
    private val offlineQueueStore: AttendanceOfflineQueueStore,
    private val getOwnViolationPointsUseCase: GetOwnViolationPointsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<HomeEffect>()
    val effect = _effect.receiveAsFlow()

    private var lastAttendanceFetchTime: Long = 0L

    private var agendaAskedFor: LocalDate? = null

    private var scheduleDate: LocalDate? = null

    private var eventsDate: LocalDate? = null

    private var pendingPunches: List<AttendancePendingPunch> = emptyList()

    private var violationPointsJob: Job? = null

    // Only the newest read may answer, or a slow one that fails late covers the answer that came after it.
    private var announcementsJob: Job? = null
    private var newestScheduleRead = 0


    private fun checkWhatsNew() {
        viewModelScope.launch {
            val seenVersion = authPreferences.getWhatsNewSeenVersion()
            val currentVersion = BuildConfig.VERSION_CODE

            if (seenVersion == null) {
                authPreferences.saveWhatsNewSeenVersion(currentVersion)
                return@launch
            }

            if (seenVersion >= currentVersion) return@launch

            val release = WhatsNewContent.current()
            if (release == null) {
                authPreferences.saveWhatsNewSeenVersion(currentVersion)
                return@launch
            }

            _uiState.update { it.copy(whatsNew = release) }
        }
    }

    private data class WidgetGate(val access: Access, val label: String, val exact: Boolean = false)

    companion object {
        private const val TAG = "HomeViewModel"
        private const val ATTENDANCE_CACHE_DURATION_MS = 30_000L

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
        refreshQueuedPunches()
        loadTodayAgenda()
        loadSchoolSettings()
        loadAnnouncements()
    }

    fun onResume() {
        val now = System.currentTimeMillis()
        refreshQueuedPunches(readExpiredConfig = now - lastAttendanceFetchTime > ATTENDANCE_CACHE_DURATION_MS)
        if (agendaAskedFor != schoolToday()) loadTodayAgenda()
    }

    private fun schoolToday(): LocalDate = LocalDate.now(schoolZone(_uiState.value.attendanceTimeZone))

    private fun observeAbility() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                _uiState.update {
                    it.copy(canSubmitAttendance = ability.canExactly(AccessCatalog.submitAttendance))
                }
            }
        }
    }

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
                // Only once the session is known good: a dead session still composes this screen until it is bounced to login.
                checkWhatsNew()
            }
        }
    }

    /** Uses /users/me and /users/me/session: /api/auth/get-session answers 401 to an OAuth access token (SG-4). */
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
            is HomeEvent.RetryAnnouncements -> {
                loadAnnouncements(forceRefresh = true)
                // The agenda card has no button of its own, and most often the same lost connection failed both.
                if (_uiState.value.isScheduleFailed) loadTodayAgenda(forceRefresh = true)
            }
            is HomeEvent.OnLogoutClick -> logout()
            is HomeEvent.OnSettingsClick -> {
                viewModelScope.launch {
                    _effect.trySend(HomeEffect.NavigateToTab(Screen.Profile.route))
                }
            }
            is HomeEvent.OnMenuClick -> {
                viewModelScope.launch {
                    // The widgets bypass MenuGridSection's tile filter, so re-check here to avoid a screen the API will 403.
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
                // Written on dismissal, not display, so a note never seen (app killed while opening) is still owed.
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
                val typeChanged = userType != _uiState.value.userType

                _uiState.update {
                    it.copy(
                        userName = userName,
                        userEmail = userEmail,
                        userType = userType
                    )
                }
                if (typeChanged) loadViolationPoints()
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
                                val typeChanged = currentUser.type != _uiState.value.userType
                                _uiState.update { it.copy(userType = currentUser.type) }
                                if (typeChanged) loadViolationPoints()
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
        // Queue as it stood when this read was sent: a punch that left it before the answer may have been replayed after the server wrote it.
        val queuedAtRequest = readQueue()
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
                            todayHoliday = resource.data?.holiday,
                            attendanceError = null
                        )
                    }
                    followQueueAfterConfig(queuedAtRequest)
                    if (agendaAskedFor != schoolToday()) loadTodayAgenda()
                }
                is Resource.Error -> {
                    Log.e(TAG, "Failed to load today attendance: ${resource.message}")
                    _uiState.update { it.copy(isAttendanceLoading = false, attendanceError = resource.message) }
                    if (resource.isOffline) openSavedAttendance()
                }
                else -> {}
            }
        }
    }

    /** Offline with nothing read yet this session: draw the card from the copy Presensi saved, as Presensi does, but only when it is today's. */
    private suspend fun openSavedAttendance() {
        if (_uiState.value.todayAttendance != null) return
        val saved = runCatching { getAttendanceConfigUseCase.saved() }
            .onFailure { e -> Log.w(TAG, "Saved attendance config unavailable", e) }
            .getOrNull()
            ?.takeIf { it.isForDateOf(System.currentTimeMillis()) }
            ?: return
        if (_uiState.value.todayAttendance != null) return
        _uiState.update {
            it.copy(
                todayAttendance = saved.config.slots.firstOrNull(),
                attendanceTimeZone = saved.config.timeZone,
                todayHoliday = saved.config.holiday
            )
        }
        publishQueuedPunches(pendingPunches)
    }

    private fun refreshAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            collectTodayAttendance()
            _uiState.update { it.copy(isRefreshing = false) }
        }
        viewModelScope.launch { validateSession() }
        loadUserData()
        loadTodayAgenda(forceRefresh = true)
        loadAnnouncements(forceRefresh = true)
        loadViolationPoints()
    }

    /** Asked only of a student account, as the web does, so teachers and staff never send the request. */
    private fun loadViolationPoints() {
        if (_uiState.value.userType != UserType.STUDENT) return
        if (violationPointsJob?.isActive == true) return
        violationPointsJob = viewModelScope.launch {
            getOwnViolationPointsUseCase().collect { resource ->
                when (resource) {
                    is Resource.Success -> _uiState.update { it.copy(violationPoints = resource.data) }
                    is Resource.Error -> Log.e(TAG, "Failed to load violation points: ${resource.message}")
                    else -> {}
                }
            }
        }
    }

    private fun loadTodayAgenda(forceRefresh: Boolean = false) {
        val today = schoolToday()
        agendaAskedFor = today
        loadTodaySchedule(today, forceRefresh)
        loadTodayEvents(today, forceRefresh)
    }

    private fun loadTodaySchedule(today: LocalDate, forceRefresh: Boolean) {
        val read = ++newestScheduleRead
        viewModelScope.launch {
            getSchedulesUseCase(forceRefresh = forceRefresh).collect { resource ->
                if (read != newestScheduleRead) return@collect
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update {
                            it.copy(
                                isScheduleLoading = true,
                                todaySchedule = if (scheduleDate == today) it.todaySchedule else emptyList()
                            )
                        }
                    }
                    is Resource.Success -> {
                        scheduleDate = today
                        _uiState.update {
                            it.copy(
                                isScheduleLoading = false,
                                isScheduleFailed = false,
                                todaySchedule = resource.data.orEmpty().todayOnly(today)
                            )
                        }
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Failed to load today schedule: ${resource.message}")
                        _uiState.update {
                            it.copy(
                                isScheduleLoading = false,
                                isScheduleFailed = true,
                                todaySchedule = if (scheduleDate == today) it.todaySchedule else emptyList()
                            )
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    private fun loadTodayEvents(today: LocalDate, forceRefresh: Boolean) {
        viewModelScope.launch {
            getMonthEntriesUseCase(YearMonth.from(today), forceRefresh = forceRefresh).collect { resource ->
                if (today != agendaAskedFor) return@collect
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update {
                            it.copy(
                                isEventsLoading = true,
                                todayEvents = if (eventsDate == today) it.todayEvents else emptyList()
                            )
                        }
                    }
                    is Resource.Success -> {
                        eventsDate = today
                        _uiState.update {
                            it.copy(
                                isEventsLoading = false,
                                isEventsFailed = false,
                                todayEvents = resource.data.orEmpty().eventsOn(today)
                            )
                        }
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Failed to load today events: ${resource.message}")
                        _uiState.update {
                            it.copy(
                                isEventsLoading = false,
                                isEventsFailed = true,
                                todayEvents = if (eventsDate == today) it.todayEvents else emptyList()
                            )
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    private fun List<CalendarEntry>.eventsOn(date: LocalDate): List<CalendarEntry> =
        entriesOn(this, date).filter { it.kind == EntryKind.EVENT }

    /** A punch gone from the queue is followed until a config read confirms it: the held config may not show it yet, and dropping it would offer the same punch again. */
    private fun refreshQueuedPunches(readExpiredConfig: Boolean = false) {
        viewModelScope.launch {
            val pending = readQueue()
            val left = pending?.let { now -> pendingPunches.filter { it.clientRequestId !in now.ids() } }.orEmpty()
            val leftQueue = left.isNotEmpty()
            if (pending != null) followQueue(pending + left)
            when {
                leftQueue -> loadTodayAttendance(forceRefresh = true)
                readExpiredConfig -> loadTodayAttendance()
            }
        }
    }

    /** A punch that left the queue while the read was in flight may have been replayed after the server answered: follow it and read once more unless the answer shows it. */
    private fun followQueueAfterConfig(queuedAtRequest: List<AttendancePendingPunch>?) {
        viewModelScope.launch {
            val pending = readQueue() ?: return@launch
            val slot = _uiState.value.todayAttendance
            val unconfirmed = queuedAtRequest.orEmpty().filter { punch ->
                punch.clientRequestId !in pending.ids() && !slot.shows(punch)
            }
            followQueue(pending + unconfirmed)
            if (unconfirmed.isNotEmpty()) loadTodayAttendance(forceRefresh = true)
        }
    }

    /** Both callers run on the main thread with no suspension before this call, so neither drops what the other kept. */
    private fun followQueue(punches: List<AttendancePendingPunch>) {
        pendingPunches = punches
        publishQueuedPunches(punches)
    }

    private suspend fun readQueue(): List<AttendancePendingPunch>? =
        runCatching { offlineQueueStore.getAll() }
            .onFailure { e -> Log.w(TAG, "Offline punch queue unavailable", e) }
            .getOrNull()

    private fun List<AttendancePendingPunch>.ids(): Set<String> = mapTo(HashSet()) { it.clientRequestId }

    private fun AttendanceSlot?.shows(punch: AttendancePendingPunch): Boolean =
        this != null && slotId == punch.slotId &&
            (if (punch.isCheckIn) checkInAt != null else checkOutAt != null)

    private fun publishQueuedPunches(queue: List<AttendancePendingPunch>) {
        _uiState.update { state ->
            val zone = schoolZone(state.attendanceTimeZone)
            val today = LocalDate.now(zone)
            val slotId = state.todayAttendance?.slotId
            val todays = queue.filter { punch ->
                (slotId == null || punch.slotId == slotId) &&
                    Instant.ofEpochMilli(punch.occurredAtEpochMillis).atZone(zone).toLocalDate() == today
            }
            state.copy(
                queuedCheckInAt = todays.filter { it.isCheckIn }.minOfOrNull { it.occurredAtEpochMillis },
                queuedCheckOutAt = todays.filter { !it.isCheckIn }.maxOfOrNull { it.occurredAtEpochMillis }
            )
        }
    }

    private fun List<ScheduleEntry>.todayOnly(today: LocalDate): List<ScheduleEntry> {
        val todayIso = today.dayOfWeek.value // 1=Senin..7=Minggu (ISO)
        val todayIndex = DayOfWeekLabels.orderIndex(todayIso)
        return filter { DayOfWeekLabels.orderIndex(it.dayOfWeek) == todayIndex }
            .sortedBy { it.order }
    }

    private fun loadAnnouncements(forceRefresh: Boolean = false) {
        announcementsJob?.cancel()
        announcementsJob = viewModelScope.launch {
            getAnnouncementsUseCase(page = 1, limit = 5, forceRefresh = forceRefresh).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update { it.copy(isAnnouncementsLoading = true) }
                    }
                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(
                                isAnnouncementsLoading = false,
                                announcementsError = null,
                                announcements = resource.data?.take(3) ?: emptyList()
                            )
                        }
                    }
                    is Resource.Error -> {
                        Log.e(TAG, "Failed to load announcements: ${resource.message}")
                        _uiState.update {
                            it.copy(
                                isAnnouncementsLoading = false,
                                announcementsError = resource.message ?: "Gagal memuat pengumuman"
                            )
                        }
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

    /** `school_base_url` stays on disk so the picker opens on the same school; it is an address, not a credential. */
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

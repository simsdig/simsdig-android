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
import com.android.core.common.settings.GetSchoolSettingsUseCase
import com.android.core.common.user.GetCurrentUserUseCase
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
    private val offlineQueueStore: AttendanceOfflineQueueStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<HomeEffect>()
    val effect = _effect.receiveAsFlow()

    private var lastAttendanceFetchTime: Long = 0L

    /** The day the agenda was last asked for, so a Beranda resumed on a later day asks again. */
    private var agendaAskedFor: LocalDate? = null

    /** The day [HomeUiState.todaySchedule] belongs to; null until a lessons read has answered. */
    private var scheduleDate: LocalDate? = null

    /** The day [HomeUiState.todayEvents] belongs to; null until a calendar read has answered. */
    private var eventsDate: LocalDate? = null

    /**
     * The punches the card follows, before they are narrowed to today's slot: this account's
     * offline queue as last read, plus any punch that has left it but that no config read has shown
     * yet (see [refreshQueuedPunches] and [followQueueAfterConfig]).
     */
    private var pendingPunches: List<AttendancePendingPunch> = emptyList()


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
        refreshQueuedPunches()
        loadTodayAgenda()
        loadSchoolSettings()
        loadAnnouncements()
    }

    fun onResume() {
        val now = System.currentTimeMillis()
        // Coming back from the Presensi screen is when a punch tapped offline has just been
        // queued; the config read cannot know it (and may not even run inside the window). The
        // queue is read first: a punch that has left it forces a config read of its own, which
        // then stands in for the one an expired window would start, so a resume reads it once.
        refreshQueuedPunches(readExpiredConfig = now - lastAttendanceFetchTime > ATTENDANCE_CACHE_DURATION_MS)
        // A Beranda left open overnight would otherwise keep listing yesterday's agenda.
        if (agendaAskedFor != schoolToday()) loadTodayAgenda()
    }

    /**
     * Today in the school's zone (the config's, else the phone's until the config has answered) —
     * the day the card's date, the holiday check and the queue filter all read, so the agenda's
     * lessons and Kegiatan are asked for that same day rather than the phone's.
     */
    private fun schoolToday(): LocalDate = LocalDate.now(schoolZone(_uiState.value.attendanceTimeZone))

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
        // The queue as it stood when this read was sent: a punch that leaves it before the answer
        // may have been replayed after the server wrote that answer (see [followQueueAfterConfig]).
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
                    // The slot and the zone the queue is narrowed by may both have just changed,
                    // and a replay may have emptied the queue since it was last read.
                    followQueueAfterConfig(queuedAtRequest)
                    // The school's zone may put today on another date than the phone's zone the
                    // agenda was first asked in; ask again for the school's day.
                    if (agendaAskedFor != schoolToday()) loadTodayAgenda()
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
        loadTodayAgenda(forceRefresh = true)
        loadAnnouncements()
    }

    /**
     * The "Agenda hari ini" row's two reads: today's lessons and today's Kegiatan from the school
     * calendar. Each runs in a coroutine of its own, so they run together and one failing never
     * holds back or wipes the other (iOS `HomeScheduleModel`). Today's holiday is not read here: it
     * comes with the attendance config ([HomeUiState.todayHoliday]).
     *
     * The day is the school's ([schoolToday]). A read still running for a day the agenda has since
     * moved past drops whatever it answers, so it can never overwrite the new day's.
     */
    private fun loadTodayAgenda(forceRefresh: Boolean = false) {
        val today = schoolToday()
        agendaAskedFor = today
        loadTodaySchedule(today, forceRefresh)
        loadTodayEvents(today, forceRefresh)
    }

    /**
     * Today's lessons. A failed read keeps the lessons on screen only when they are [today]'s; a
     * previous day's are dropped rather than passed off as today's.
     */
    private fun loadTodaySchedule(today: LocalDate, forceRefresh: Boolean) {
        viewModelScope.launch {
            getSchedulesUseCase(forceRefresh = forceRefresh).collect { resource ->
                if (today != agendaAskedFor) return@collect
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

    /**
     * Today's Kegiatan from the school calendar (KB SG-A-17; GET api/calendar/entries needs no
     * grant). Only Kegiatan: a Libur in the calendar may be another group's, so the agenda takes
     * today's holiday from the attendance config, which names the reader's own. The same-day rule
     * of [loadTodaySchedule] applies on a failure.
     */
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

    /** The Kegiatan covering [date], in the order the server sent them. */
    private fun List<CalendarEntry>.eventsOn(date: LocalDate): List<CalendarEntry> =
        entriesOn(this, date).filter { it.kind == EntryKind.EVENT }

    /**
     * Reads this account's offline punch queue, so the card follows a punch tapped offline instead
     * of offering it again — as the Presensi screen does (`AttendanceViewModel.refreshQueuedPunches`).
     *
     * A punch that has left the queue since the last read was replayed (or refused) by the server,
     * which the config held here — up to [ATTENDANCE_CACHE_DURATION_MS] old — does not show yet.
     * Dropping its flag against that config would offer the same punch again, so it is still
     * followed, next to whatever the queue holds now, and the config is read afresh; that read's
     * answer ([followQueueAfterConfig]) is what lets it go. Until then it stays in [pendingPunches],
     * so a failed read asks again on the next resume.
     *
     * [readExpiredConfig] is a resume's own config read, past its window: started here once the
     * queue is known, so it is skipped when the read forced above already covers it.
     */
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

    /**
     * Follows the queue once a config read has answered, [queuedAtRequest] being the queue as it
     * stood when that read was sent (null when it could not be read).
     *
     * A punch already gone from the queue then was replayed before the server wrote this answer,
     * so the answer shows it and the flags follow the queue as it is now. A punch that left the
     * queue *while* the read was in flight may have been replayed after the server answered: unless
     * the answer's slot already shows it, it is still followed — whether or not its flag was up
     * already, as on a cold start whose queue read came after the replay — and the config is read
     * once more; that read is sent with the punch already gone, so it settles the card.
     */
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

    /**
     * Makes [punches] — the queue plus any punch replayed but not yet shown by a config — what the
     * card follows, raising and lowering both flags from that one list. Both callers run on the
     * main thread and decide with no suspension before this call, so neither drops what the other
     * just kept: [refreshQueuedPunches] carries over every punch [pendingPunches] still follows, and
     * [followQueueAfterConfig] keeps every punch its config answer may not show yet.
     */
    private fun followQueue(punches: List<AttendancePendingPunch>) {
        pendingPunches = punches
        publishQueuedPunches(punches)
    }

    /** This account's offline punch queue, or null when it cannot be read. */
    private suspend fun readQueue(): List<AttendancePendingPunch>? =
        runCatching { offlineQueueStore.getAll() }
            .onFailure { e -> Log.w(TAG, "Offline punch queue unavailable", e) }
            .getOrNull()

    /**
     * Matched by [AttendancePendingPunch.clientRequestId], not by value: the app rewrites an entry
     * in place (its sticky `isClockChanged`), which is still the same punch in the queue.
     */
    private fun List<AttendancePendingPunch>.ids(): Set<String> = mapTo(HashSet()) { it.clientRequestId }

    /** Whether this slot, as the server answered it, already records [punch]. */
    private fun AttendanceSlot?.shows(punch: AttendancePendingPunch): Boolean =
        this != null && slotId == punch.slotId &&
            (if (punch.isCheckIn) checkInAt != null else checkOutAt != null)

    /**
     * Narrows [queue] to today's punches for the card's slot: a punch tapped on another day and
     * still queued is not today's, and one queued against another slot is not this card's.
     */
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
                queuedCheckIn = todays.any { it.isCheckIn },
                queuedCheckOut = todays.any { !it.isCheckIn }
            )
        }
    }

    /**
     * Filters the caller's own timetable — already narrowed to their class or teaching load by the
     * repository — down to today's periods, sorted by [ScheduleEntry.order]. Core numbers
     * [ScheduleEntry.dayOfWeek] Minggu-first (0..6), java.time numbers it Senin-first (1..7), so
     * both sides go through [DayOfWeekLabels.orderIndex] which normalizes the two.
     */
    private fun List<ScheduleEntry>.todayOnly(today: LocalDate): List<ScheduleEntry> {
        val todayIso = today.dayOfWeek.value // 1=Senin..7=Minggu (ISO)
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

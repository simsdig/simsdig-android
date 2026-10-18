package com.android.feature.attendance.ui

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.files.ResolveAssetUrlUseCase
import com.android.core.common.session.SessionRepository
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.LocationData
import com.android.feature.attendance.domain.model.PeriodicTapRequest
import com.android.feature.attendance.domain.model.SavedAttendanceConfig
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.StatusSource
import com.android.feature.attendance.domain.usecase.CancelAttendanceSubmissionUseCase
import com.android.feature.attendance.domain.usecase.ClockInUseCase
import com.android.feature.attendance.domain.usecase.ClockIntegrity
import com.android.feature.attendance.domain.usecase.ClockOutUseCase
import com.android.feature.attendance.domain.usecase.ClockReading
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceWeekUseCase
import com.android.feature.attendance.domain.usecase.OfflineDay
import com.android.feature.attendance.domain.usecase.LateTolerance
import com.android.feature.attendance.domain.usecase.PeriodicTapSchedule
import com.android.feature.attendance.domain.usecase.PeriodicTapUseCase
import com.android.feature.attendance.domain.usecase.ZoneDetector
import com.android.feature.attendance.data.local.AttendanceEvidenceStore
import com.android.feature.attendance.data.local.AttendanceFailedPunchStore
import com.android.feature.attendance.data.local.AttendanceOfflineQueueStore
import com.android.feature.attendance.data.local.AttendancePendingPunch
import com.android.feature.attendance.data.local.AttendancePunchEvidence
import com.android.feature.attendance.util.AttendancePhoto
import com.android.feature.attendance.util.AttendancePhotoFileStore
import com.android.feature.attendance.util.AttendancePhotoStamp
import com.android.feature.attendance.util.DeviceClock
import com.android.feature.attendance.util.LocationService
import com.android.feature.attendance.worker.AttendanceOfflineScheduler
import com.android.feature.attendance.worker.AttendancePeriodicReminderScheduler
import com.android.feature.attendance.worker.AttendancePunchNotifier
import com.android.feature.attendance.worker.PeriodicReminderPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * MVVM (blueprint §3): one-off signals stay on the [AttendanceEffect] Channel, [AttendanceScreen]
 * wires the public functions into an [AttendanceActions] holder for the stateless
 * [AttendanceContent]. Rebuilt for the Core attendance rework (AND-60) and again for the v2
 * contract (SG-108): every rule the app used to compute client-side (time windows, lateness, zone
 * type) is decided server-side and handed back as [AttendanceSlot.state] — this class only reads
 * that state and renders it.
 */
class AttendanceViewModel(
    private val locationService: LocationService,
    private val clockInUseCase: ClockInUseCase,
    private val clockOutUseCase: ClockOutUseCase,
    private val getAttendanceConfigUseCase: GetAttendanceConfigUseCase,
    /** The weekly schedule and the holidays (SG-200): the schedule sheet, and any offline day. */
    private val getAttendanceWeekUseCase: GetAttendanceWeekUseCase,
    private val getAttendanceRecordsUseCase: GetAttendanceRecordsUseCase,
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val uploadOkHttpClient: OkHttpClient,
    private val sessionRepository: SessionRepository,
    private val photoFileStore: AttendancePhotoFileStore,
    private val offlineQueueStore: AttendanceOfflineQueueStore,
    private val evidenceStore: AttendanceEvidenceStore,
    private val failedPunchStore: AttendanceFailedPunchStore,
    private val punchNotifier: AttendancePunchNotifier,
    private val offlineScheduler: AttendanceOfflineScheduler,
    private val periodicTapUseCase: PeriodicTapUseCase,
    private val deviceClock: DeviceClock,
    private val periodicReminderScheduler: AttendancePeriodicReminderScheduler,
    private val cancelAttendanceSubmissionUseCase: CancelAttendanceSubmissionUseCase,
    private val resolveAssetUrl: ResolveAssetUrlUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AttendanceUiState())
    val uiState = _uiState.asStateFlow()

    /**
     * Buffered on purpose. Every emission here is a `trySend` from a place that cannot afford to
     * suspend, and on an unbuffered (rendezvous) channel `trySend` fails the moment the collector is
     * not already parked at `receive` — which is exactly the case for two signals sent back to back,
     * like the punch toast immediately followed by the late-warning dialog. One of them was simply
     * being dropped, and the reader saw nothing at all.
     */
    private val _effect = Channel<AttendanceEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    companion object {
        private const val TAG = "AttendanceViewModel"
        private val DEFAULT_TIMEZONE = TimeZone.getDefault().id
        private val HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm", Locale("id", "ID"))
        private val DISPLAY_TIME = DateTimeFormatter.ofPattern("HH.mm", Locale("id", "ID"))
        private val DAY_MONTH_YEAR = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("id", "ID"))
        private val WEEKDAY_DAY_MONTH_YEAR = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale("id", "ID"))
        private val DAY = DateTimeFormatter.ofPattern("d", Locale("id", "ID"))

        /** A filing reaches at most 92 days ahead; `/me/history` refuses a page over 100. */
        private const val LEAVE_WINDOW_DAYS = 93L
        private const val LEAVE_PAGE_SIZE = 100

        /**
         * The dates of one filing as the Leave card writes them, the way iOS does: "Minggu,
         * 20 September 2026", "20 – 22 September 2026", "30 September 2026 – 2 Oktober 2026".
         */
        internal fun leaveRangeLabel(from: LocalDate, to: LocalDate): String = when {
            from == to -> from.format(WEEKDAY_DAY_MONTH_YEAR)
            from.year == to.year && from.month == to.month -> "${from.format(DAY)} – ${to.format(DAY_MONTH_YEAR)}"
            else -> "${from.format(DAY_MONTH_YEAR)} – ${to.format(DAY_MONTH_YEAR)}"
        }

        /**
         * The reader's own filing that covers [today]: its run of consecutive days with the same
         * status, from today on. The route cancels one date at a time, so the Leave card cancels
         * this whole run — "hari ini dan tanggal berikutnya".
         */
        internal fun ownRunFrom(today: String, records: List<AttendanceRecord>): List<String> {
            val own = records.filter { it.statusSource == StatusSource.SELF }.associateBy { it.date }
            val first = own[today] ?: return emptyList()
            val run = mutableListOf<String>()
            var day = runCatching { LocalDate.parse(today) }.getOrNull() ?: return emptyList()
            while (true) {
                val record = own[day.toString()] ?: break
                if (record.outcome != first.outcome) break
                run += day.toString()
                day = day.plusDays(1)
            }
            return run
        }

        /**
         * How many of today's rows to ask history for. One per slot, so a single day can only ever
         * return a handful — but asking for exactly one would silently pick another slot's row on a
         * multi-slot day.
         */
        private const val TODAY_RECORD_LIMIT = 5
    }

    // Server-time trust: an offset captured once per config fetch, applied on top of the
    // device's monotonic clock for the live per-second ticker — never the raw device wall clock.
    private var serverTimeOffsetMillis: Long = 0L

    /**
     * Both phone clocks, and the server's, at the moment `/me/config` last answered — what a tap made
     * offline is judged against to tell whether the phone clock was set by hand (KB SG-A-12 rule 86).
     * See [ClockIntegrity.isSuspiciousAt].
     */
    private var clockAnchor: ClockReading? = null
    private var serverMillisAtAnchor: Long? = null

    /**
     * The school's own timezone, from the config. Every displayed time on this screen is resolved
     * through it — the ticker, the recap's month range, and the punch stamps alike.
     *
     * The stamps used to be formatted in the *device's* timezone while the arc's "now" came from the
     * school's, so a phone set to WIB looking at a WITA school placed the check-in bead an hour off
     * and reported an hour of extra time at school (or, before check-out, a negative duration that
     * made the metric disappear). Indonesia spans three zones, so this was one setting away.
     */
    private var displayZoneId: ZoneId = ZoneId.of(DEFAULT_TIMEZONE)

    init {
        loadIdentity()
        resumeQueuedPunches()
        viewModelScope.launch {
            // Evidence follows config rather than racing it: today's date is resolved in the
            // school's timezone, which only the config knows, and the lookup needs the slot the
            // config picked.
            loadConfig()
            // After the config, for the school's today; beside the evidence, which does not need it.
            launch { loadWeek() }
            refreshTodayEvidence()
        }
        startClock()
    }

    /**
     * Re-enqueues the replay worker when this account still has punches waiting.
     *
     * The queue is scoped to the account that filled it, so a punch queued before signing out is
     * invisible — and therefore un-replayable — until that account is back. Scheduling only when a
     * punch is queued would strand it there; opening the screen is the moment the owner is known to
     * be back. The unique work is enqueued with KEEP, so this is a no-op when a replay is pending.
     */
    private fun resumeQueuedPunches() {
        viewModelScope.launch {
            runCatching { offlineQueueStore.getAll() }
                .onSuccess { pending -> if (pending.isNotEmpty()) offlineScheduler.scheduleReplay() }
                .onFailure { e -> Log.w(TAG, "Could not check the offline punch queue", e) }
        }
    }

    /**
     * Name and role for the header. Role is wording only — see [AttendanceRole]; the API, the slot
     * and the rules are identical for students, teachers and staff.
     */
    private fun loadIdentity() {
        viewModelScope.launch {
            try {
                val userType = sessionRepository.getCachedUserType()
                val userName = sessionRepository.getCachedUserName()
                _uiState.update {
                    it.copy(
                        userType = userType,
                        userName = userName,
                        role = AttendanceRole.fromUserType(userType)
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load cached identity", e)
            }
        }
    }

    /**
     * Today's evidence: the note and declared status the server holds, plus the photo only this
     * device has.
     *
     * The record comes from `/attendance/me/history` narrowed to today rather than from the punch
     * response, so it survives a refresh, a relaunch and a punch made elsewhere — `/me/config` says
     * *when* the punches happened and nothing about what was sent with them. The photo has no
     * server-side source at all; see [AttendancePunchEvidence].
     *
     * Local evidence is read first and unconditionally: it needs no network, and a failed history
     * call should still leave the photo on screen.
     */
    private suspend fun refreshTodayEvidence() {
        val today = nowInSchoolZone().toLocalDate().toString()
        val slotId = _uiState.value.activeSlot?.slotId

        // Before the sweep below, which needs to know these photos still have an owner.
        refreshFailedPunches()
        refreshQueuedPunches(today, slotId)

        runCatching {
            evidenceStore.pruneOtherDates(today)
            evidenceStore.getForDate(today)
        }.onSuccess { local ->
            // A slot filter only when there is a slot to filter by — an entry saved for today's slot
            // must not vanish because the config hasn't landed yet.
            val forSlot = local.filter { slotId == null || it.slotId == slotId }
            _uiState.update {
                it.copy(
                    checkInEvidence = forSlot.lastOrNull { entry -> entry.isCheckIn },
                    checkOutEvidence = forSlot.lastOrNull { entry -> !entry.isCheckIn }
                )
            }
            sweepOrphanedPhotos(local)
        }.onFailure { e ->
            Log.w(TAG, "Local punch evidence unavailable", e)
        }

        getAttendanceRecordsUseCase(page = 1, limit = TODAY_RECORD_LIMIT, from = today, to = today)
            .collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        val records = resource.data.orEmpty()
                        val record = records.firstOrNull { it.slotId == slotId } ?: records.firstOrNull()
                        _uiState.update { it.copy(todayRecord = record) }
                        refreshLeave(today, record)
                    }
                    // Best-effort, exactly like the recap: the card falls back to what the device
                    // kept rather than raising a second error toast for a summary nobody asked for.
                    is Resource.Error -> Log.w(TAG, "Today's record unavailable: ${resource.message}")
                    else -> {}
                }
            }
        // The record decides whether today still owes a periodic tap.
        syncPeriodicReminders()
    }

    /**
     * Punches the replay worker sent while the app was closed and the server refused.
     *
     * Read on every evidence refresh, so a failure that arrived overnight is on screen the moment
     * this opens — the notification is what reaches someone who isn't looking, this is what is still
     * here when they do.
     */
    private suspend fun refreshFailedPunches() {
        runCatching { failedPunchStore.getAll() }
            .onSuccess { failures -> _uiState.update { it.copy(failedPunches = failures) } }
            .onFailure { e -> Log.w(TAG, "Failed-punch records unavailable", e) }
    }

    /**
     * Acknowledges a refused replay: drops the record (and the photo it was holding) and clears the
     * notification that announced it, so the tray and the screen can't disagree.
     */
    /**
     * A punch that has now actually landed answers the failure that preceded it, so the banner goes
     * with it rather than sitting under a check-in the screen is simultaneously reporting as done.
     * Matched on gate, not on the idempotency key — the successful punch is a new attempt with a new
     * key by definition.
     */
    private suspend fun clearFailuresFor(slotId: String, isCheckIn: Boolean) {
        runCatching {
            failedPunchStore.getAll()
                .filter { it.slotId == slotId && it.isCheckIn == isCheckIn }
                .forEach { entry ->
                    failedPunchStore.remove(entry.clientRequestId)
                    punchNotifier.cancel(entry.clientRequestId)
                }
        }.onFailure { e -> Log.w(TAG, "Could not clear superseded failures", e) }
    }

    /**
     * Today's punches still waiting in the offline queue, for the timeline to show greyed rather than
     * missing. A punch tapped on another day and still queued is not today's, so it stays out.
     */
    private suspend fun refreshQueuedPunches(today: String, slotId: String?) {
        runCatching { offlineQueueStore.getAll() }
            .onSuccess { pending ->
                val todays = pending.filter { entry ->
                    (slotId == null || entry.slotId == slotId) &&
                        Instant.ofEpochMilli(entry.occurredAtEpochMillis).atZone(displayZoneId).toLocalDate().toString() == today
                }
                _uiState.update {
                    it.copy(
                        queuedCheckIn = todays.lastOrNull { entry -> entry.isCheckIn }?.toQueuedUi(),
                        queuedCheckOut = todays.lastOrNull { entry -> !entry.isCheckIn }?.toQueuedUi()
                    )
                }
            }
            .onFailure { e -> Log.w(TAG, "Offline punch queue unavailable", e) }
    }

    private fun AttendancePendingPunch.toQueuedUi() = QueuedPunchUi(
        time = Instant.ofEpochMilli(occurredAtEpochMillis).atZone(displayZoneId).format(DISPLAY_TIME),
        note = note,
        photoPath = localPhotoFilePath
    )

    /** The dates the Leave card's "Batalkan laporan" withdraws. See [ownRunFrom]. */
    private var leaveRun: List<String> = emptyList()

    /**
     * What the Leave card lists for a declared day: the status, its dates, the photo and note a
     * self-filed status carries, and the letter behind one the school approved.
     *
     * The range is read from the reader's own filings ahead, since a record is one day: a Sakit
     * filed for three days is three rows. A letter's or an admin's day is shown as the day itself —
     * this screen does not know how far the letter runs, and one day is still true.
     */
    private suspend fun refreshLeave(today: String, record: AttendanceRecord?) {
        if (record == null || !record.outcome.isDeclared) {
            leaveRun = emptyList()
            _uiState.update { it.copy(leave = null) }
            return
        }
        val isOwn = record.statusSource == StatusSource.SELF
        val run = if (isOwn) {
            val until = runCatching { LocalDate.parse(today).plusDays(LEAVE_WINDOW_DAYS).toString() }.getOrNull()
            var rows: List<AttendanceRecord> = emptyList()
            if (until != null) {
                getAttendanceRecordsUseCase(page = 1, limit = LEAVE_PAGE_SIZE, from = today, to = until)
                    .collect { resource -> if (resource is Resource.Success) rows = resource.data.orEmpty() }
            }
            ownRunFrom(today, rows + record).ifEmpty { listOf(today) }
        } else {
            listOf(today)
        }
        leaveRun = if (isOwn) run else emptyList()

        val photoUrl = record.evidenceKey?.let { key -> (resolveAssetUrl(key) as? Resource.Success)?.data }
        val from = runCatching { LocalDate.parse(run.first()) }.getOrNull()
        val to = runCatching { LocalDate.parse(run.last()) }.getOrNull()
        _uiState.update {
            it.copy(
                leave = LeaveUi(
                    status = record.outcome.label,
                    dateRange = if (from != null && to != null) leaveRangeLabel(from, to) else today,
                    photo = photoUrl,
                    isPdf = record.isEvidencePdf,
                    note = record.note?.takeIf { note -> note.isNotBlank() },
                    letterNumber = record.letterNumber
                        ?.takeIf { number -> number.isNotBlank() && record.statusSource == StatusSource.LETTER },
                    canCancel = isOwn,
                    isCancelling = false
                )
            )
        }
    }

    /**
     * "Batalkan laporan": withdraws the reader's own filing from today on (KB SG-A-12 rule 80).
     * The route takes one date, so the run is cancelled day by day and stops at the first refusal —
     * the screen is then re-read, and says what is still on record.
     */
    fun cancelLeave() {
        val dates = leaveRun
        val leave = _uiState.value.leave ?: return
        if (dates.isEmpty() || leave.isCancelling) return
        viewModelScope.launch {
            _uiState.update { it.copy(leave = it.leave?.copy(isCancelling = true)) }
            var failure: String? = null
            for (date in dates) {
                cancelAttendanceSubmissionUseCase(date).collect { resource ->
                    if (resource is Resource.Error) {
                        failure = if (resource.isOffline) {
                            "Tidak ada koneksi. Laporan belum dibatalkan — coba lagi saat online."
                        } else {
                            resource.message ?: "Laporan gagal dibatalkan"
                        }
                    }
                }
                if (failure != null) break
            }
            _effect.trySend(
                failure?.let { AttendanceEffect.ShowToast(it, ToastType.ERROR) }
                    ?: AttendanceEffect.ShowToast("Laporan ${leave.status} dibatalkan.", ToastType.SUCCESS)
            )
            loadConfig(suppressFailureToast = true)
            refreshTodayEvidence()
        }
    }

    fun onDismissFailedPunch(clientRequestId: String) {
        viewModelScope.launch {
            runCatching { failedPunchStore.remove(clientRequestId) }
                .onFailure { e -> Log.w(TAG, "Could not clear failed punch", e) }
            punchNotifier.cancel(clientRequestId)
            refreshFailedPunches()
        }
    }

    /**
     * Deletes stored photos nothing points at any more.
     *
     * The owners of a path are today's evidence, the offline queue, an unacknowledged failure, and
     * the capture currently in hand; a file outside all of them is unreachable. Run alongside the
     * evidence refresh because that is where the first of those lists is already being read.
     *
     * The three stores are read across every account, not just the one signed in: those records are
     * scoped per user, the photo directory is not, and a punch waiting for its own account to come
     * back still owns its file. Sweeping on the current account's view alone would delete the
     * evidence out from under it.
     */
    private suspend fun sweepOrphanedPhotos(todayEvidence: List<AttendancePunchEvidence>) {
        runCatching {
            val keep = buildSet {
                todayEvidence.forEach { entry -> entry.photoFilePath?.let(::add) }
                evidenceStore.getAllForEveryUser().forEach { entry -> entry.photoFilePath?.let(::add) }
                offlineQueueStore.getAllForEveryUser().forEach { entry -> entry.localPhotoFilePath?.let(::add) }
                // A refused punch's photo is the only proof it was ever attempted — it outlives the
                // queue entry on purpose, and the sweep must not undo that.
                failedPunchStore.getAllForEveryUser().forEach { entry -> entry.photoFilePath?.let(::add) }
                _uiState.value.localPhotoFilePath?.let(::add)
            }
            photoFileStore.deleteUnreferenced(keep)
        }.onFailure { e ->
            Log.w(TAG, "Photo sweep skipped", e)
        }
    }

    // ---- Public intents (were MVI events) ------------------------------------

    /**
     * The location permission came back granted.
     *
     * This used to answer with a full [loadConfig] + evidence reload on top of the one [init] had
     * already started a moment earlier — the permission gate reports its grant on every entry, so
     * every visit opened two identical config requests. Nothing good could come of the second one:
     * the two race, and the loser's verdict lands on a screen the winner has already settled (see
     * the staleness guard in [loadConfig] for what that used to do).
     *
     * Location is the only part that actually needed the permission. The config is re-fetched only
     * when the first attempt left nothing on screen — the case this call was really covering.
     */
    fun onLocationPermissionGranted() {
        _uiState.update { it.copy(isLocationPermissionMissing = false) }
        fetchLocation()

        val state = _uiState.value
        if (state.config == null && !state.isLoading) {
            viewModelScope.launch {
                loadConfig()
                refreshTodayEvidence()
            }
        }
    }

    fun retryLocation() = fetchLocation()

    fun clockIn() = performClockIn()

    fun clockOut() = performClockOut()

    fun onMemoChanged(memo: String) {
        _uiState.update { it.copy(memo = memo) }
    }

    fun periodicTap() = performPeriodicTap()

    fun onPhotoCaptured(uri: Uri?) {
        _uiState.update { it.copy(capturedPhotoUri = uri) }
    }

    fun onPhotoReadyForUpload(bytes: ByteArray, fileName: String) = uploadPhoto(bytes, fileName)

    fun onRemovePhoto() {
        _uiState.value.localPhotoFilePath?.let(photoFileStore::delete)
        _uiState.update { it.copy(capturedPhotoUri = null, uploadedPhotoKey = null, localPhotoFilePath = null) }
    }

    fun onCameraUnavailable() {
        _uiState.update { it.copy(isCameraAvailable = false) }
    }

    fun onLocationPermissionDenied() {
        _uiState.update {
            it.copy(
                hasLoadedLocation = true,
                isLocationPermissionMissing = true,
                locationState = LocationFetchState.Error,
                locationErrorMessage = "Izin lokasi diperlukan untuk presensi"
            )
        }
        updateInitialLoadingState()
    }

    fun dismissMockLocationDialog() {
        _uiState.update { it.copy(showMockLocationDialog = false) }
    }

    fun refresh() = performRefresh()

    // --------------------------------------------------------------------------

    /**
     * Pull-to-refresh used to `launch { loadConfig() }` and friends and then `join()` them — but each
     * of those functions launched its own coroutine internally and returned immediately, so all three
     * joins completed before a single request had left the device and the spinner vanished within a
     * frame. They're suspend functions now, so this actually waits for the work it's reporting on.
     */
    private fun performRefresh() {
        // A refresh already running is the same refresh: the card's retry button and the pull
        // gesture reach this from two places, and stacking them only multiplies the requests whose
        // results all but one of will be thrown away — while whichever finishes first clears the
        // spinner out from under the others.
        if (_uiState.value.isRefreshing) return

        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val configJob = launch { loadConfig() }
            val locationJob = launch { refreshLocation() }
            configJob.join()
            // Refreshed on every online read too (KB SG-A-12 rule 102), once today is known.
            val weekJob = launch { loadWeek() }
            locationJob.join()
            weekJob.join()
            // Follows config: today's date is resolved in the school's timezone, and the evidence
            // lookup needs the slot config picked.
            refreshTodayEvidence()
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    /**
     * A newer config load supersedes this one entirely — its result is not merely preferred, it is
     * the only one allowed to write.
     *
     * Without this, a slow attempt that finally gives up still ran the failure branch below, and the
     * toast there is gated on [AttendanceUiState.isConfigUnavailable] — which a *newer, successful*
     * load had by then set to false. So the reader was shown "Masalah koneksi internet" over a
     * screen that was fully loaded, up to a minute after the fact, once per failed attempt still in
     * flight. Refreshing again only queued more of them.
     */
    private var configRequestId: Long = 0

    /**
     * The last punch the server itself confirmed, exactly as it confirmed it.
     *
     * Every gate field on screen used to be written by one function alone — [applyConfig], fed by a
     * *second* round-trip fired after the success toast had already gone out. So a departure the
     * server had accepted showed up only if that refetch also succeeded, quickly, and picked the same
     * slot; when it didn't, the screen kept the pre-punch state under a toast promising otherwise.
     *
     * This holds only stamps the punch response returned — never one this client invented — so
     * replaying it below can restate the server's answer but can never fabricate one. [date] scopes
     * it to the day it belongs to, and it lives in memory only: a relaunch falls back to
     * `/me/config` with nothing left to argue about.
     */
    private data class ConfirmedPunch(
        val slotId: String,
        val date: String,
        val checkInAt: String?,
        val checkOutAt: String?
    )

    private var confirmedPunch: ConfirmedPunch? = null

    /**
     * @param suppressFailureToast for the refetch that follows a punch, where the screen is already
     * correct (the punch response wrote it) and a connection toast landing a second after "Berhasil
     * presensi keluar" only reads as a contradiction of it.
     */
    private suspend fun loadConfig(suppressFailureToast: Boolean = false) {
        val requestId = ++configRequestId
        _uiState.update { it.copy(isLoading = true) }
        getAttendanceConfigUseCase().collect { resource ->
            if (requestId != configRequestId) return@collect
            when (resource) {
                is Resource.Loading -> {}
                is Resource.Success -> {
                    resource.data?.let { applyConfig(it) }
                    _uiState.update { it.copy(isLoading = false, hasLoadedConfig = true, configError = null) }
                }
                is Resource.Error -> {
                    if (openedFromSavedConfig(resource, requestId)) return@collect
                    val message = resource.message ?: "Gagal memuat data presensi"
                    // A toast is enough while a config is already on screen — everything on it is
                    // still true and the reader can punch. With nothing to fall back on there is no
                    // slot, so the button below is inert whatever the reader does: that has to be
                    // said in place, and it has to stay, rather than vanish with the toast.
                    _uiState.update { it.onConfigFailure(message) }
                    if (!_uiState.value.isConfigUnavailable) {
                        if (suppressFailureToast) {
                            Log.w(TAG, "Post-punch config refetch failed: $message — screen already holds the confirmed punch, staying quiet")
                        } else {
                            _effect.trySend(AttendanceEffect.ShowToast(message, ToastType.ERROR))
                        }
                    }
                }
                is Resource.Idle -> {}
            }
            updateInitialLoadingState()
        }
    }

    /**
     * Opens the screen on today's saved answer when the read could not reach the server (KB SG-A-12
     * rule 103) — drawn as if it had just landed, with no card and no toast. Answers whether it did.
     *
     * Only a transport failure (no network, timeout), and only with nothing on screen yet: a
     * refusal is the server's own word and keeps its card, and a config already on screen is the
     * server's latest — a saved one could only be older. Only an answer for the phone's today, too
     * ([SavedAttendanceConfig.isForDateOf]); another day's slot would be offered as today's. The
     * repository only ever hands back the signed-in account's own copy.
     */
    private suspend fun openedFromSavedConfig(failure: Resource.Error<AttendanceConfig>, requestId: Long): Boolean {
        if (!failure.isOffline || _uiState.value.config != null) return false

        val saved = runCatching { getAttendanceConfigUseCase.saved() }
            .onFailure { e -> Log.w(TAG, "Saved config unavailable", e) }
            .getOrNull()
            ?: return false
        // A newer load may have started while the copy was read; it alone writes then.
        if (requestId != configRequestId) return true
        val config = if (saved.isForDateOf(deviceClock.read().wallMillis)) {
            saved.config
        } else {
            savedDayFromWeek(saved) ?: run {
                Log.i(TAG, "Saved config is from ${saved.config.serverTime}, not today, and no week is saved — keeping the failure")
                return false
            }
        }
        if (requestId != configRequestId) return true

        applyConfig(config, receivedAt = saved.receivedAt)
        _uiState.update { it.copy(isLoading = false, hasLoadedConfig = true, configError = null) }
        updateInitialLoadingState()
        return true
    }

    /**
     * Today drawn from the saved week when the saved config is another day's (SG-200, KB SG-A-12
     * rules 99 and 100): the weekday's windows, or the holiday's name, or no schedule — see
     * [OfflineDay]. Null when no week was ever saved for this account.
     *
     * Today is the phone's clock moved by the offset the saved answer had, read in the school's
     * zone from that answer — the same "now" the screen ticks on once [applyConfig] takes it, so the
     * date on screen and the day drawn under it agree. Today's punches still in the queue count as
     * made, as the server would count them once they land.
     */
    private suspend fun savedDayFromWeek(saved: SavedAttendanceConfig): AttendanceConfig? {
        val week = runCatching { getAttendanceWeekUseCase.saved() }
            .onFailure { e -> Log.w(TAG, "Saved week unavailable", e) }
            .getOrNull()
            ?: return null
        val zone = runCatching { ZoneId.of(saved.config.timeZone) }.getOrNull()
            ?: runCatching { ZoneId.of(week.timeZone) }.getOrNull()
            ?: return null
        val serverMillis = runCatching { Instant.parse(saved.config.serverTime).toEpochMilli() }.getOrNull()
        val offset = serverMillis?.let { it - saved.receivedAt.wallMillis } ?: 0L
        // Exactly the instant nowInSchoolZone() answers once applyConfig() has taken this answer.
        val now = Instant.ofEpochMilli(System.currentTimeMillis() + offset).atZone(zone)
        val today = now.toLocalDate()

        val queued = runCatching { offlineQueueStore.getAll() }
            .onFailure { e -> Log.w(TAG, "Offline punch queue unavailable", e) }
            .getOrDefault(emptyList())
            .filter { entry ->
                entry.slotId == week.groupId &&
                    Instant.ofEpochMilli(entry.occurredAtEpochMillis).atZone(zone).toLocalDate() == today
            }
        val checkInMinute = queued.filter { it.isCheckIn }.minOfOrNull { it.occurredAtEpochMillis }
            ?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalTime() }
            ?.let { it.hour * 60 + it.minute }

        _uiState.update { it.copy(week = week) }
        Log.i(TAG, "Saved config is from ${saved.config.serverTime}, drawing $today from the saved week")
        return OfflineDay.config(
            saved = saved.config,
            week = week,
            now = now,
            queuedCheckInMinute = checkInMinute,
            hasQueuedCheckOut = queued.any { !it.isCheckIn }
        )
    }

    /**
     * The weekly schedule and the holidays, refreshed on every open and every refresh (KB SG-A-12
     * rule 102). The repository saves each answer and, offline, hands back the saved one. A failure
     * keeps whatever week is on screen: the schedule sheet falls back to today's schedules.
     */
    private suspend fun loadWeek() {
        val today = nowInSchoolZone().toLocalDate()
        when (val resource = getAttendanceWeekUseCase(today)) {
            is Resource.Success -> resource.data?.let { week -> _uiState.update { it.copy(week = week) } }
            is Resource.Error -> Log.w(TAG, "Weekly schedule unavailable: ${resource.message}")
            else -> {}
        }
    }

    /**
     * @param receivedAt both phone clocks when [config] arrived, for a saved answer drawn later.
     * Null for an answer that has just arrived, read against the clocks as they are now.
     */
    private fun applyConfig(config: AttendanceConfig, receivedAt: ClockReading? = null) {
        val serverMillis = runCatching { Instant.parse(config.serverTime).toEpochMilli() }.getOrNull()
        if (receivedAt == null) {
            serverTimeOffsetMillis = serverMillis?.let { it - System.currentTimeMillis() } ?: 0L
            // Taken alongside, for the clock-change check only; the offset above stays on the same
            // clock the ticker adds it to.
            clockAnchor = deviceClock.read()
        } else {
            // A saved answer's server time is hours old by now. Read against the moment it arrived,
            // the ticker keeps the offset it had then rather than going back to that hour, and a
            // punch queued from it is judged for a hand-set clock exactly as if the screen had
            // stayed open since (ClockIntegrity) — instead of every one of them looking set back.
            serverTimeOffsetMillis = serverMillis?.let { it - receivedAt.wallMillis } ?: 0L
            clockAnchor = receivedAt
        }
        serverMillisAtAnchor = serverMillis

        // Set before any stamp below is formatted — extractTime() reads it.
        displayZoneId = safeZoneId(config.timeZone)

        // Today is assumed to surface one DAILY slot — but if the server ever returns more than
        // one (multi-shift schedule, a stray PRAYER slot, a leftover test slot), blindly taking
        // index 0 can silently show the WRONG slot's status while the real actionable one sits
        // unused in the array. Prefer whichever DAILY slot is actually actionable right now.
        if (config.slots.size > 1) {
            Log.w(
                TAG,
                "applyConfig(): server returned ${config.slots.size} slots " +
                    "(${config.slots.joinToString { "${it.code}:${it.kind}:${it.state}" }}) — " +
                    "picking the most actionable one instead of index 0"
            )
        }
        //
        // The slot just punched outranks all of it. "Actionable" is the right preference right up
        // until a departure lands: the slot then leaves the actionable set (CHECK_OUT → DONE), the
        // first predicate stops matching it, and selection falls through to *array order* — which on
        // any day carrying more than one DAILY slot can hand the screen a different slot whose
        // `checkOutAt` is null, reverting the very punch that was just confirmed.
        val justPunchedId = confirmedPunchForToday()?.slotId
        val actionable = config.slots.firstOrNull {
            it.kind == SlotKind.DAILY && (it.state == SlotState.CHECK_IN || it.state == SlotState.CHECK_OUT)
        } ?: config.slots.firstOrNull { it.kind == SlotKind.DAILY } ?: config.slots.firstOrNull()
        val justPunched = justPunchedId?.let { id -> config.slots.firstOrNull { it.slotId == id } }
        if (justPunched != null && justPunched.slotId != actionable?.slotId) {
            Log.w(
                TAG,
                "applyConfig(): keeping the slot that was just punched (${justPunched.slotId}) — " +
                    "array order would have selected ${actionable?.slotId} instead"
            )
        }
        val slot = mergeConfirmedPunch(justPunched ?: actionable)

        val today = nowInSchoolZone().toLocalDate().toString()
        _uiState.update {
            it.copy(
                config = config,
                activeSlot = slot,
                // A new day starts the periodic taps over.
                periodicTapMinutes = if (it.periodicTapDate == today) it.periodicTapMinutes else emptyList(),
                periodicMet = if (it.periodicTapDate == today) it.periodicMet else null,
                periodicRequired = if (it.periodicTapDate == today) it.periodicRequired else null,
                periodicTapDate = today,
                hasClockedIn = slot?.checkInAt != null,
                hasClockedOut = slot?.checkOutAt != null,
                clockInTime = slot?.checkInAt?.extractTime(),
                clockOutTime = slot?.checkOutAt?.extractTime(),
                isWithinClockInWindow = slot?.state == SlotState.CHECK_IN,
                isWithinClockOutWindow = slot?.state == SlotState.CHECK_OUT,
                hasEnteredClockOutPeriod = slot?.state == SlotState.CHECK_OUT
            )
        }

        syncPeriodicReminders()

        val state = _uiState.value
        val lat = state.latitude
        val lng = state.longitude
        if (lat != null && lng != null) {
            updateZoneStatus(lat, lng)
        } else {
            updateButtonStates()
        }
    }

    /**
     * Hands today's periodic tap to [AttendancePeriodicReminderScheduler], so the reminder for each
     * period arrives with the app closed (KB SG-A-12 rule 17), or clears it when today asks for none:
     * no interval, a declared day ([AttendanceUiState.currentPeriod] asks nothing then either), or a
     * day already checked out of.
     *
     * The plan names the account it was made for, so a reminder that outlives a sign-out stays silent
     * for whoever signs in next.
     */
    private fun syncPeriodicReminders() {
        val state = _uiState.value
        val slot = state.activeSlot
        val schedule = PeriodicTapSchedule.from(slot?.window)
        val owesTaps = slot != null && schedule != null && !state.hasClockedOut &&
            state.todayRecord?.outcome?.isDeclared != true
        val date = nowInSchoolZone().toLocalDate()
        val zoneId = displayZoneId
        val offset = serverTimeOffsetMillis

        viewModelScope.launch {
            runCatching {
                val userId = sessionRepository.getCachedUserId()?.takeIf { it.isNotBlank() }
                if (!owesTaps || slot == null || schedule == null || userId == null) {
                    periodicReminderScheduler.cancel()
                } else {
                    periodicReminderScheduler.schedule(
                        PeriodicReminderPlan(
                            date = date,
                            zoneId = zoneId,
                            schedule = schedule,
                            groupId = slot.groupId,
                            userId = userId,
                            serverOffsetMillis = offset
                        )
                    )
                }
            }.onFailure { e -> Log.w(TAG, "Could not plan the periodic tap reminder", e) }
        }
    }

    /**
     * The confirmed punch, but only while it is still today's — a stamp that outlived its date is
     * dropped here rather than allowed to leak onto tomorrow's slot in a long-lived process.
     */
    private fun confirmedPunchForToday(): ConfirmedPunch? {
        val today = nowInSchoolZone().toLocalDate().toString()
        val punch = confirmedPunch ?: return null
        if (punch.date != today) {
            confirmedPunch = null
            return null
        }
        return punch
    }

    /**
     * Restates what the server already confirmed, and only where the config has nothing to say.
     *
     * [applyConfig] stays the canonical writer: a config that carries a stamp always wins, so a
     * server-side correction (a manual override rewriting the time, say) still lands. This fills
     * *nulls* only — which means the value shown can never be one the server didn't issue.
     *
     * Having to fill anything is itself the finding: `POST /me/check-out` answered 201 with a
     * `checkOutAt`, and `GET /me/config` — which derives both `state` and `checkOutAt` from the same
     * day-record row — still reports none. That disagreement is server-side, so it is logged loudly
     * rather than smoothed over silently.
     */
    private fun mergeConfirmedPunch(slot: AttendanceSlot?): AttendanceSlot? {
        val punch = confirmedPunchForToday() ?: return slot
        if (slot == null || slot.slotId != punch.slotId) return slot

        if (slot.checkOutAt == null && punch.checkOutAt != null) {
            Log.e(
                TAG,
                "config still reports checkOutAt=null for slot ${slot.slotId} (state=${slot.state}) " +
                    "after the server confirmed it at ${punch.checkOutAt} — the punch wrote it, /me/config disagrees"
            )
        }
        if (slot.checkInAt == null && punch.checkInAt != null) {
            Log.e(
                TAG,
                "config still reports checkInAt=null for slot ${slot.slotId} (state=${slot.state}) " +
                    "after the server confirmed it at ${punch.checkInAt} — the punch wrote it, /me/config disagrees"
            )
        }

        return slot.copy(
            checkInAt = slot.checkInAt ?: punch.checkInAt,
            checkOutAt = slot.checkOutAt ?: punch.checkOutAt
        )
    }

    /**
     * Writes the gate the server just stamped, straight from the punch response.
     *
     * This is what makes the screen agree with the toast at the moment the toast is sent, instead of
     * one round-trip later. Deliberately narrow: it touches the two stamp-derived pairs and nothing
     * else — no window flags, and no `state`, which the server owns and computes from this same
     * stamp. [AttendanceUiState.isDayComplete] already reads `hasClockedOut`, so the action bar
     * swaps to its finished strip without this client asserting a `DONE` it wasn't told about.
     *
     * A record with no stamp writes nothing at all; see the caller, where that case is reported for
     * what it is rather than dressed up as a success.
     */
    private fun applyConfirmedPunch(slot: AttendanceSlot, record: AttendanceRecord, isCheckIn: Boolean) {
        val stamp = (if (isCheckIn) record.checkInAt else record.checkOutAt) ?: return

        // The server's own attribution wins over the slot this screen thought it was punching.
        val slotId = record.slotId.takeIf { it.isNotBlank() } ?: slot.slotId
        if (slotId != slot.slotId) {
            Log.e(
                TAG,
                "Punch came back attributed to slot $slotId but was sent for ${slot.slotId} — " +
                    "trusting the server's attribution, leaving the on-screen slot alone"
            )
        }

        // Keeps the other gate's stamp when both are punched in one session: the response for a
        // departure carries the morning's `checkInAt` too, but a partial response must not erase it.
        val previous = confirmedPunchForToday()?.takeIf { it.slotId == slotId }
        confirmedPunch = ConfirmedPunch(
            slotId = slotId,
            date = record.date.takeIf { it.isNotBlank() } ?: nowInSchoolZone().toLocalDate().toString(),
            checkInAt = record.checkInAt ?: previous?.checkInAt,
            checkOutAt = record.checkOutAt ?: previous?.checkOutAt
        )

        if (slotId != slot.slotId || _uiState.value.activeSlot?.slotId != slot.slotId) return

        _uiState.update {
            if (isCheckIn) {
                it.copy(
                    activeSlot = it.activeSlot?.copy(checkInAt = stamp),
                    hasClockedIn = true,
                    clockInTime = stamp.extractTime()
                )
            } else {
                it.copy(
                    activeSlot = it.activeSlot?.copy(checkOutAt = stamp),
                    hasClockedOut = true,
                    clockOutTime = stamp.extractTime()
                )
            }
        }
        updateButtonStates()
    }

    private fun updateZoneStatus(latitude: Double, longitude: Double) {
        val state = _uiState.value
        val config = state.config ?: return
        val slot = state.activeSlot

        // Accuracy is deliberately not part of this: it belongs in the payload (the server stores it
        // for audit) and in `LocationService`'s decision to accept a fix at all, but it used to widen
        // the fence by its own value here — a boundary the server does not share.
        val isInsideZone = !ZoneDetector.isGeofenceEnforced(slot, config.zones) ||
            ZoneDetector.isInsideAnyZone(latitude, longitude, config.zones)

        _uiState.update { it.copy(isUserInsideZone = isInsideZone) }

        updateButtonStates()
    }

    private fun updateButtonStates() {
        val state = _uiState.value
        val slot = state.activeSlot
        val hasValidLocation = state.locationState == LocationFetchState.Success && !state.isMockLocationDetected

        // One rule for both gates (KB SG-A-12 rule 34): from inside a zone. The reason that used to
        // let an arrival through from outside is gone with SG-104 — a punch carries no status — so
        // the two gates are symmetric again. An unenforced geofence reads as inside the zone at the
        // one place that decides it ([updateZoneStatus]).
        val isClockInEnabled = hasValidLocation &&
            slot?.state == SlotState.CHECK_IN &&
            state.isUserInsideZone

        val isClockOutEnabled = hasValidLocation &&
            slot?.state == SlotState.CHECK_OUT &&
            state.isUserInsideZone

        _uiState.update {
            it.copy(
                isClockInEnabled = isClockInEnabled,
                isClockOutEnabled = isClockOutEnabled
            )
        }
    }

    private fun startClock() {
        viewModelScope.launch {
            val localeId = Locale("id", "ID")
            val dateFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", localeId)
            val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", localeId)

            while (isActive) {
                val now = ZonedDateTime.ofInstant(
                    Instant.ofEpochMilli(System.currentTimeMillis() + serverTimeOffsetMillis),
                    displayZoneId
                )
                _uiState.update {
                    it.copy(
                        currentDate = now.format(dateFormatter),
                        currentTime = now.format(timeFormatter),
                        // The day arc positions its fill, its marker and its countdown against this.
                        // The wall-clock strings above are kept for the date line only — the arc
                        // replaced the ticking HH:mm:ss hero that used to consume them.
                        nowSecondOfDay = now.toLocalTime().toSecondOfDay()
                    )
                }
                delay(1000)
            }
        }
    }

    private fun safeZoneId(timezone: String): ZoneId =
        runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.of(DEFAULT_TIMEZONE) }

    /**
     * "Now" as the school reckons it: the server-corrected instant read in the school's timezone.
     *
     * Every date this class derives goes through here — the recap's month range and the day the
     * evidence is filed under alike. A phone in WIB at a WITA school is an hour from midnight away
     * from filing a punch under the wrong date otherwise.
     */
    private fun nowInSchoolZone(): ZonedDateTime = ZonedDateTime.ofInstant(
        Instant.ofEpochMilli(System.currentTimeMillis() + serverTimeOffsetMillis),
        displayZoneId
    )

    fun fetchLocation() {
        viewModelScope.launch { refreshLocation() }
    }

    private suspend fun refreshLocation() {
        _uiState.update {
            it.copy(
                locationState = LocationFetchState.Fetching,
                showMockLocationDialog = false,
                locationErrorMessage = null
            )
        }

        when (val result = locationService.getCurrentLocation()) {
            is Resource.Success -> {
                val location = result.data ?: return
                _uiState.update {
                    it.copy(
                        locationState = LocationFetchState.Success,
                        hasLoadedLocation = true,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        accuracy = location.accuracy,
                        isMockLocationDetected = false,
                        showMockLocationDialog = false,
                        locationErrorMessage = null
                    )
                }
                updateInitialLoadingState()
                updateZoneStatus(location.latitude, location.longitude)
            }
            is Resource.Error -> {
                val isMockLocation = result.data?.isMock == true || result.message == LocationService.MOCK_LOCATION_ERROR_MESSAGE
                _uiState.update {
                    it.copy(
                        locationState = LocationFetchState.Error,
                        hasLoadedLocation = true,
                        latitude = result.data?.latitude,
                        longitude = result.data?.longitude,
                        accuracy = result.data?.accuracy,
                        isMockLocationDetected = isMockLocation,
                        showMockLocationDialog = isMockLocation,
                        locationErrorMessage = result.message
                    )
                }
                updateInitialLoadingState()
                _effect.trySend(
                    AttendanceEffect.ShowToast(result.message ?: "Gagal mengambil lokasi", ToastType.ERROR)
                )
            }
            else -> {}
        }
    }

    private fun performClockIn() {
        val state = _uiState.value
        // One request at a time: a periodic tap in flight shares this punch's photo and note.
        if (state.isSubmitting || state.isPeriodicSubmitting) return
        val slot = state.activeSlot
        val hasValidLocation = state.locationState == LocationFetchState.Success && !state.isMockLocationDetected

        // Deliberately NOT the same gate as `isClockInEnabled`: that flag also requires being
        // inside the zone, which would make the message below — the one that names the actual
        // problem — unreachable on the tap that needs it.
        val isEligibleToClockIn = hasValidLocation && slot?.state == SlotState.CHECK_IN

        if (slot == null || !isEligibleToClockIn) {
            _effect.trySend(AttendanceEffect.ShowToast(clockInDisabledMessage(state), ToastType.ERROR))
            return
        }

        if (state.isMockLocationDetected) {
            handleMockLocationBlocked(state.locationErrorMessage)
            return
        }

        if (!state.isUserInsideZone) {
            _effect.trySend(AttendanceEffect.ShowToast(outsideZoneMessage(state, isCheckIn = true), ToastType.WARNING))
            return
        }

        // Photo presence (not upload completion) is what's mandatory — offline capture is still
        // valid evidence, it just hasn't reached the server yet.
        if (state.isPhotoRequired && state.capturedPhotoUri == null) {
            _effect.trySend(AttendanceEffect.ShowToast("Foto wajib diambil untuk presensi ini", ToastType.ERROR))
            return
        }

        submitPunch(slot, isCheckIn = true)
    }

    private fun performClockOut() {
        val state = _uiState.value
        if (state.isSubmitting || state.isPeriodicSubmitting) return
        val slot = state.activeSlot
        val hasValidLocation = state.locationState == LocationFetchState.Success && !state.isMockLocationDetected

        // Same reasoning as performClockIn: gating on `isClockOutEnabled` would fold the zone check in
        // here too, which makes the message below — the one that names the actual problem —
        // unreachable on the tap that needs it.
        val isEligibleToClockOut = hasValidLocation && slot?.state == SlotState.CHECK_OUT

        if (slot == null || !isEligibleToClockOut) {
            _effect.trySend(AttendanceEffect.ShowToast(clockOutDisabledMessage(state), ToastType.ERROR))
            return
        }

        if (state.isMockLocationDetected) {
            handleMockLocationBlocked(state.locationErrorMessage)
            return
        }

        // A punch has one rule and no bypass: it comes from inside a zone, or it does not happen.
        // There is nothing to offer here, so this says where the punch has to be made from.
        if (!state.isUserInsideZone) {
            _effect.trySend(AttendanceEffect.ShowToast(outsideZoneMessage(state, isCheckIn = false), ToastType.WARNING))
            return
        }

        if (state.isPhotoRequired && state.capturedPhotoUri == null) {
            _effect.trySend(AttendanceEffect.ShowToast("Foto wajib diambil untuk presensi ini", ToastType.ERROR))
            return
        }

        submitPunch(slot, isCheckIn = false)
    }

    private fun submitPunch(slot: AttendanceSlot, isCheckIn: Boolean) {
        viewModelScope.launch {
            // The moment of the tap, on both phone clocks. A punch that ends up queued is reported at
            // this time (KB SG-A-12 rule 86), not at the moment the request finally gave up — and it
            // is what a later clock change is measured against.
            val tapReading = deviceClock.read()
            val isClockSuspicious = ClockIntegrity.isSuspiciousAt(serverMillisAtAnchor, clockAnchor, tapReading)
            val intendedNote = _uiState.value.memo

            _uiState.update { it.copy(isSubmitting = true, locationState = LocationFetchState.Fetching) }

            val freshLocation = when (val locResult = locationService.getCurrentLocation()) {
                is Resource.Success -> {
                    val loc = locResult.data
                    if (loc != null) {
                        _uiState.update {
                            it.copy(
                                locationState = LocationFetchState.Success,
                                latitude = loc.latitude,
                                longitude = loc.longitude,
                                accuracy = loc.accuracy,
                                isMockLocationDetected = false,
                                showMockLocationDialog = false,
                                locationErrorMessage = null
                            )
                        }
                        updateZoneStatus(loc.latitude, loc.longitude)
                    }
                    loc
                }
                is Resource.Error -> {
                    handleLocationErrorBeforeSubmit(locResult)
                    _effect.trySend(
                        AttendanceEffect.ShowToast(locResult.message ?: "Gagal mengambil lokasi", ToastType.ERROR)
                    )
                    null
                }
                else -> null
            }

            if (freshLocation == null) {
                _uiState.update { it.copy(isSubmitting = false) }
                return@launch
            }

            // The gates in performClockIn/Out ran against the fix the screen was already holding.
            // This is the fix actually being submitted, and `updateZoneStatus` has just re-judged the
            // zone from it — so the outside-zone rule has to be re-checked here or a punch validated
            // inside the fence gets sent from outside it, to be refused by the server. Two
            // consecutive fixes near the boundary genuinely can disagree.
            if (!_uiState.value.isUserInsideZone) {
                val noun = if (isCheckIn) "masuk" else _uiState.value.role.checkOutNoun
                _uiState.update { it.copy(isSubmitting = false) }
                _effect.trySend(
                    AttendanceEffect.ShowToast(
                        "Lokasi terbaru ada di luar area sekolah. Presensi $noun harus dilakukan dari dalam area.",
                        ToastType.WARNING
                    )
                )
                return@launch
            }

            // A photo captured while offline never got a key — if connectivity is back by the
            // time the user actually taps submit, retry the upload once so the fast path (a key
            // sent directly) still wins over deferring to the offline queue.
            val localPhotoPath = _uiState.value.localPhotoFilePath
            val photoRefusal = if (_uiState.value.uploadedPhotoKey == null && localPhotoPath != null) {
                retryPendingPhotoUpload(localPhotoPath)
            } else {
                null
            }

            // The server refuses a punch that owes it photo evidence and arrives without a
            // `photoKey`, and it refuses it with a 422 the reader can do nothing about — on a screen
            // that had already accepted their photo. If staging that photo was *refused* (as opposed
            // to unreachable), stop here and say so, because both sending and queuing would only
            // reproduce the same refusal. An unreachable server falls through: the queue replays the
            // photo and the punch together once there's a connection.
            if (_uiState.value.isPhotoRequired && _uiState.value.uploadedPhotoKey == null && photoRefusal != null) {
                _uiState.update { it.copy(isSubmitting = false) }
                _effect.trySend(
                    AttendanceEffect.ShowToast(
                        "Presensi ini wajib berfoto, tapi fotonya gagal diunggah: $photoRefusal",
                        ToastType.ERROR
                    )
                )
                return@launch
            }

            val state = _uiState.value
            val request = AttendancePunchRequest(
                slotId = slot.slotId,
                latitude = freshLocation.latitude,
                longitude = freshLocation.longitude,
                accuracyMeters = freshLocation.accuracy,
                photoKey = state.uploadedPhotoKey,
                note = intendedNote.ifBlank { null },
                clientRequestId = UUID.randomUUID().toString()
            )

            val resultFlow = if (isCheckIn) clockInUseCase(request) else clockOutUseCase(request)
            resultFlow.collect { resource ->
                when (resource) {
                    is Resource.Loading -> {}
                    is Resource.Success -> {
                        val record = resource.data
                        // Filed before the state below drops the path, and deliberately NOT deleted:
                        // this photo is the only copy of what was just sent, since no /me payload
                        // returns one. The store owns the file from here — it prunes it tomorrow.
                        //
                        // Skipped entirely when the server answered `alreadyPresent`: it wrote
                        // nothing, and it returns before promoting the staged photo, so this punch
                        // sent no evidence anywhere. Filing it would overwrite the first arrival's
                        // real evidence with a selfie the server never kept.
                        if (record?.alreadyPresent != true) {
                            evidenceStore.save(
                                AttendancePunchEvidence(
                                    date = record?.date?.takeIf { it.isNotBlank() }
                                        ?: nowInSchoolZone().toLocalDate().toString(),
                                    slotId = slot.slotId,
                                    isCheckIn = isCheckIn,
                                    photoFilePath = state.localPhotoFilePath,
                                    note = request.note,
                                    recordedAtEpochMillis = System.currentTimeMillis()
                                )
                            )
                        }
                        clearFailuresFor(slot.slotId, isCheckIn)
                        // Before the toast below is composed, so the screen it lands on already
                        // agrees with what it says.
                        if (record != null) applyConfirmedPunch(slot, record, isCheckIn)
                        _uiState.update {
                            it.copy(
                                lateMinutes = record?.lateMinutes ?: 0,
                                lateMessage = if (record?.isLate == true) LateTolerance.generateLateMessage(record.lateMinutes) else "",
                                capturedPhotoUri = null,
                                uploadedPhotoKey = null,
                                localPhotoFilePath = null,
                                memo = ""
                            )
                        }
                        // The server accepted the punch and returned the day *without* the stamp this
                        // punch was supposed to write. The known cause is server-side and not visible
                        // from here: a day an admin set (`statusSource` ADMIN), which the recompute
                        // leaves alone. What matters is that nothing was recorded — so this must not be announced as a success,
                        // and the response goes in the log where it can be recognised.
                        val stamp = if (isCheckIn) record?.checkInAt else record?.checkOutAt
                        val acceptedButUnrecorded = record != null && !record.alreadyPresent && stamp == null
                        if (acceptedButUnrecorded) {
                            Log.e(
                                TAG,
                                "Punch accepted without a ${if (isCheckIn) "checkInAt" else "checkOutAt"}: " +
                                    "slotId=${slot.slotId} clientRequestId=${request.clientRequestId} record=$record"
                            )
                        } else {
                            // The other gate's stamp is not this punch's business, but a departure
                            // filed against a day with no arrival at all is worth seeing.
                            val counterpart = if (isCheckIn) record?.checkOutAt else record?.checkInAt
                            if (record != null && !isCheckIn && counterpart == null) {
                                Log.w(TAG, "Check-out recorded on a day with no checkInAt: record=$record")
                            }
                        }
                        _effect.trySend(
                            if (acceptedButUnrecorded) {
                                AttendanceEffect.ShowToast(punchNotRecordedMessage(isCheckIn), ToastType.WARNING)
                            } else {
                                AttendanceEffect.ShowToast(punchSuccessMessage(record, isCheckIn), ToastType.SUCCESS)
                            }
                        )
                        // The dialog announces what this punch just cost, so it belongs to a punch
                        // that changed something. An `alreadyPresent` reply changed nothing — the
                        // lateness on the record is the morning's, already reported at the time, and
                        // raising it again would read as a second penalty for tapping twice. A punch
                        // the server never recorded changed nothing either.
                        if (record?.isLate == true && !record.alreadyPresent && !acceptedButUnrecorded) {
                            _effect.trySend(AttendanceEffect.ShowLateWarningDialog(record.lateMinutes))
                        }
                        // The button stays busy until the refetch settles: it is the only thing
                        // stopping a second punch from being sent against a slot whose state the
                        // screen hasn't re-read yet, and nothing else on screen renders this load.
                        try {
                            loadConfig(suppressFailureToast = true)
                            refreshTodayEvidence()
                        } finally {
                            _uiState.update { it.copy(isSubmitting = false) }
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        if (resource.isOffline) {
                            offlineQueueStore.add(
                                AttendancePendingPunch(
                                    clientRequestId = request.clientRequestId,
                                    slotId = request.slotId,
                                    isCheckIn = isCheckIn,
                                    latitude = request.latitude,
                                    longitude = request.longitude,
                                    accuracyMeters = request.accuracyMeters,
                                    note = request.note,
                                    localPhotoFilePath = state.localPhotoFilePath,
                                    queuedAtEpochMillis = System.currentTimeMillis(),
                                    tapWallMillis = tapReading.wallMillis,
                                    tapElapsedMillis = tapReading.elapsedMillis,
                                    tapBootCount = tapReading.bootCount,
                                    isClockChanged = isClockSuspicious
                                )
                            )
                            offlineScheduler.scheduleReplay()
                            _uiState.update {
                                it.copy(
                                    capturedPhotoUri = null,
                                    uploadedPhotoKey = null,
                                    localPhotoFilePath = null,
                                    memo = ""
                                )
                            }
                            // The queued punch moves the screen on at once (Figma "Offline (queued)"):
                            // a queued arrival offers Pulang, a queued departure reads Selesai, rather
                            // than offering the same punch again until the next refresh.
                            refreshQueuedPunches(nowInSchoolZone().toLocalDate().toString(), request.slotId)
                            // Deliberately not a flat promise that it will be recorded. The punch is
                            // sent with the time it was tapped, but the server refuses one that
                            // arrives after its day has ended — the wording says what actually
                            // happens next, and the failure banner/notification says how it ended.
                            _effect.trySend(
                                AttendanceEffect.ShowToast(
                                    "Tidak ada koneksi internet. Presensi tersimpan di perangkat dan akan dikirim " +
                                        "otomatis saat koneksi kembali.",
                                    ToastType.WARNING
                                )
                            )
                        } else {
                            // The server refused the punch itself (Figma "Rejected"): said in a dialog
                            // that stays until read, not a toast that may be gone before it is.
                            _effect.trySend(
                                AttendanceEffect.ShowRejected(resource.message ?: "Gagal melakukan presensi")
                            )
                        }
                    }
                    is Resource.Idle -> {}
                }
            }
        }
    }

    /**
     * A periodic tap (KB SG-A-12 rules 17, 18 and 90), held to the rules of the schedule's punches:
     * from inside a zone, with a photo when the schedule asks for one, never with a faked location.
     *
     * Never queued offline. The server judges a periodic tap by its own clock and its schema takes
     * no offline time, so a tap delivered after the network returned would count for whatever period
     * it arrived in — the reader is told to try again instead.
     */
    private fun performPeriodicTap() {
        val state = _uiState.value
        val slot = state.activeSlot
        if (state.isPeriodicSubmitting || state.isSubmitting) return

        val refusal = when {
            slot == null || state.currentPeriod == null -> "Tidak ada tap berkala yang diminta saat ini."
            state.isMockLocationDetected -> null
            state.locationState != LocationFetchState.Success ->
                state.locationErrorMessage ?: "Lokasi belum tersedia"
            !state.isUserInsideZone -> "Tap berkala harus dilakukan dari dalam area sekolah."
            state.isPhotoRequired && state.capturedPhotoUri == null -> "Foto wajib diambil untuk tap berkala ini"
            else -> null
        }
        if (state.isMockLocationDetected) {
            handleMockLocationBlocked(state.locationErrorMessage)
            return
        }
        if (refusal != null || slot == null) {
            _effect.trySend(AttendanceEffect.ShowToast(refusal ?: "", ToastType.WARNING))
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isPeriodicSubmitting = true) }

            // The fix actually sent, re-judged against the zone, exactly as a punch does.
            val fix = when (val result = locationService.getCurrentLocation()) {
                is Resource.Success -> result.data?.also { loc ->
                    _uiState.update {
                        it.copy(
                            locationState = LocationFetchState.Success,
                            latitude = loc.latitude,
                            longitude = loc.longitude,
                            accuracy = loc.accuracy,
                            isMockLocationDetected = false,
                            showMockLocationDialog = false,
                            locationErrorMessage = null
                        )
                    }
                    updateZoneStatus(loc.latitude, loc.longitude)
                }
                is Resource.Error -> {
                    handleLocationErrorBeforeSubmit(result)
                    _effect.trySend(
                        AttendanceEffect.ShowToast(result.message ?: "Gagal mengambil lokasi", ToastType.ERROR)
                    )
                    null
                }
                else -> null
            }
            if (fix == null) {
                _uiState.update { it.copy(isPeriodicSubmitting = false) }
                return@launch
            }
            if (!_uiState.value.isUserInsideZone) {
                _uiState.update { it.copy(isPeriodicSubmitting = false) }
                _effect.trySend(
                    AttendanceEffect.ShowToast(
                        "Lokasi terbaru ada di luar area sekolah. Tap berkala harus dilakukan dari dalam area.",
                        ToastType.WARNING
                    )
                )
                return@launch
            }

            val localPhotoPath = _uiState.value.localPhotoFilePath
            val photoRefusal = if (_uiState.value.uploadedPhotoKey == null && localPhotoPath != null) {
                retryPendingPhotoUpload(localPhotoPath)
            } else {
                null
            }
            if (_uiState.value.isPhotoRequired && _uiState.value.uploadedPhotoKey == null) {
                _uiState.update { it.copy(isPeriodicSubmitting = false) }
                _effect.trySend(
                    AttendanceEffect.ShowToast(
                        photoRefusal?.let { "Foto tap berkala gagal diunggah: $it" }
                            ?: "Foto belum terunggah. Periksa koneksi, lalu coba lagi.",
                        ToastType.ERROR
                    )
                )
                return@launch
            }

            val request = PeriodicTapRequest(
                slotId = slot.slotId,
                latitude = fix.latitude,
                longitude = fix.longitude,
                accuracyMeters = fix.accuracy,
                photoKey = _uiState.value.uploadedPhotoKey,
                note = _uiState.value.memo.ifBlank { null },
                clientRequestId = UUID.randomUUID().toString()
            )

            periodicTapUseCase(request).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        val result = resource.data
                        val tappedAt = result?.occurredAt?.let { stamp ->
                            runCatching { Instant.parse(stamp).atZone(displayZoneId) }.getOrNull()
                        } ?: nowInSchoolZone()
                        val minute = tappedAt.toLocalTime().toSecondOfDay() / 60
                        _uiState.update {
                            it.copy(
                                isPeriodicSubmitting = false,
                                periodicTapMinutes = it.periodicTapMinutes + minute,
                                periodicTapDate = tappedAt.toLocalDate().toString(),
                                periodicMet = result?.metPeriods ?: it.periodicMet,
                                periodicRequired = result?.requiredPeriods ?: it.periodicRequired,
                                capturedPhotoUri = null,
                                uploadedPhotoKey = null,
                                localPhotoFilePath = null,
                                memo = ""
                            )
                        }
                        val coverage = result?.takeIf { it.requiredPeriods > 0 }
                            ?.let { " (${it.metPeriods} dari ${it.requiredPeriods} periode)" }
                            .orEmpty()
                        _effect.trySend(
                            AttendanceEffect.ShowToast(
                                "Tap berkala pukul ${tappedAt.format(HOUR_MINUTE)} tercatat$coverage",
                                ToastType.SUCCESS
                            )
                        )
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isPeriodicSubmitting = false) }
                        val message = if (resource.isOffline) {
                            "Tidak ada koneksi. Tap berkala tidak bisa disimpan untuk dikirim nanti — coba lagi saat online."
                        } else {
                            resource.message ?: "Gagal mengirim tap berkala"
                        }
                        _effect.trySend(AttendanceEffect.ShowToast(message, ToastType.ERROR))
                    }
                    else -> {}
                }
            }
        }
    }

    /**
     * What the punch actually became, not merely that it was accepted.
     *
     * Only a surprising verdict is named. A check-in leaves the day `PENDING` or `PRESENT` — the day
     * isn't over — and saying so on every ordinary morning would report a problem that isn't one.
     * What is surprising is a day the punch did not move: a status a letter or an admin set stands
     * whatever the phone says (KB SG-A-12 rules 79 and 87), so the reader is told the day still reads
     * Dinas Luar, say, rather than a plain "Berhasil".
     *
     * A second check-in is answered first and in its own words: the server accepts it, writes
     * nothing, and returns the day as it already stands ([AttendanceRecord.alreadyPresent]). What it
     * deliberately does not say is *how* the first arrival was recorded, so neither does this — the
     * phone and the fingerprint machine establish the same presence, and which one got there first
     * is not this screen's story to tell.
     */
    private fun punchSuccessMessage(record: AttendanceRecord?, isCheckIn: Boolean): String {
        val verb = if (isCheckIn) "masuk" else "keluar"
        val at = (if (isCheckIn) record?.checkInAt else record?.checkOutAt)?.extractTime()
        val whenText = if (at != null) " pada $at" else ""

        if (record?.alreadyPresent == true) {
            return "Kamu sudah tercatat hadir hari ini$whenText"
        }

        val outcome = record?.outcome
        return when {
            outcome == null -> "Berhasil presensi $verb$whenText"
            outcome.isDeclared -> "Presensi $verb$whenText tercatat. Status hari ini tetap ${outcome.label}"
            outcome == AttendanceOutcome.ABSENT -> "Presensi $verb$whenText tercatat sebagai ${outcome.label}"
            else -> "Berhasil presensi $verb$whenText"
        }
    }

    /**
     * The punch was accepted and nothing was written.
     *
     * Deliberately not "Berhasil": the request succeeded, but the thing the reader came to do did
     * not happen, and saying otherwise leaves them believing a departure is on file that isn't. It
     * names what to try and who to ask, because there is nothing on this screen that can fix it —
     * the cause is on the server, and the log line alongside this carries what admin needs.
     */
    private fun punchNotRecordedMessage(isCheckIn: Boolean): String {
        val noun = if (isCheckIn) "masuk" else _uiState.value.role.checkOutNoun
        return "Server menerima presensi $noun, tapi belum mencatat jamnya. " +
            "Coba muat ulang halaman ini — kalau jamnya tetap kosong, hubungi admin sekolah."
    }

    /**
     * An ISO 8601 instant as "HH:mm" **in the school's timezone** — the same zone the ticker and the
     * day arc run on. Formatting these in the device's zone instead is what put the check-in bead an
     * hour off the arc for a phone whose timezone doesn't match the school's.
     */
    private fun String.extractTime(): String? = runCatching {
        OffsetDateTime.parse(this).atZoneSameInstant(displayZoneId)
    }.recoverCatching {
        Instant.parse(this).atZone(displayZoneId)
    }.getOrNull()?.format(HOUR_MINUTE)

    private fun clockInDisabledMessage(state: AttendanceUiState): String {
        return when {
            state.isMockLocationDetected -> LocationService.MOCK_LOCATION_ERROR_MESSAGE
            state.locationState != LocationFetchState.Success -> state.locationErrorMessage ?: "Lokasi belum tersedia"
            state.hasClockedIn -> "Anda sudah presensi masuk hari ini"
            state.activeSlot?.state == SlotState.CLOSED -> "Presensi masuk sudah ditutup"
            state.activeSlot?.state == SlotState.NOT_OPEN -> "Presensi masuk belum dibuka"
            !state.isUserInsideZone -> outsideZoneMessage(state, isCheckIn = true)
            else -> "Presensi masuk tidak dapat dilakukan saat ini"
        }
    }

    private fun clockOutDisabledMessage(state: AttendanceUiState): String {
        return when {
            state.isMockLocationDetected -> LocationService.MOCK_LOCATION_ERROR_MESSAGE
            state.locationState != LocationFetchState.Success -> state.locationErrorMessage ?: "Lokasi belum tersedia"
            state.hasClockedOut -> "Anda sudah presensi keluar hari ini"
            state.activeSlot?.state == SlotState.CLOSED -> "Presensi keluar sudah ditutup"
            state.activeSlot?.state == SlotState.NOT_OPEN -> "Belum waktunya presensi keluar"
            !state.isUserInsideZone -> outsideZoneMessage(state, isCheckIn = false)
            else -> "Presensi keluar tidak dapat dilakukan saat ini"
        }
    }

    /**
     * The one thing a punch from outside the fence can be told (KB SG-A-12 rule 34).
     *
     * There is no reason to pick and no note that helps: both gates take the zone as their only rule.
     * What the reader most needs to know next depends on the gate. At the departure, that the day is
     * not lost — a morning punch already settled it as Hadir, and the missing departure is a flag on
     * the report. At the arrival, that someone who cannot come in files Izin, Sakit, Dinas Luar or
     * Cuti instead — said only when this reader may file one.
     */
    private fun outsideZoneMessage(state: AttendanceUiState, isCheckIn: Boolean): String {
        val noun = if (isCheckIn) "masuk" else state.role.checkOutNoun
        val base = "Presensi $noun harus dilakukan dari dalam area sekolah"
        return when {
            !isCheckIn && state.hasClockedIn -> "$base. Kehadiran hari ini tetap tercatat."
            isCheckIn && state.canReportAbsence -> "$base. Tidak bisa hadir? Ajukan izin lewat tombol di bawah."
            else -> "$base."
        }
    }

    private fun updateInitialLoadingState() {
        val state = _uiState.value
        val isReady = state.hasLoadedConfig && state.hasLoadedLocation
        _uiState.update { it.copy(isInitialLoading = !isReady) }
    }

    private fun handleLocationErrorBeforeSubmit(result: Resource.Error<LocationData>) {
        val isMockLocation = result.data?.isMock == true || result.message == LocationService.MOCK_LOCATION_ERROR_MESSAGE
        _uiState.update {
            it.copy(
                isSubmitting = false,
                locationState = LocationFetchState.Error,
                hasLoadedLocation = true,
                latitude = result.data?.latitude,
                longitude = result.data?.longitude,
                accuracy = result.data?.accuracy,
                isMockLocationDetected = isMockLocation,
                showMockLocationDialog = isMockLocation,
                locationErrorMessage = result.message
            )
        }
    }

    private fun handleMockLocationBlocked(message: String?) {
        _uiState.update {
            it.copy(
                isSubmitting = false,
                locationState = LocationFetchState.Error,
                isMockLocationDetected = true,
                showMockLocationDialog = true,
                locationErrorMessage = message ?: LocationService.MOCK_LOCATION_ERROR_MESSAGE
            )
        }
        _effect.trySend(
            AttendanceEffect.ShowToast(message ?: LocationService.MOCK_LOCATION_ERROR_MESSAGE, ToastType.ERROR)
        )
    }

    private fun uploadPhoto(bytes: ByteArray, fileName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingPhoto = true) }

            // Stamped with the date, the time and the coordinates before anything else touches these
            // bytes (KB SG-A-12 rule 35), including the durable copy below: the queued file has to
            // be the same one that will eventually upload. Downscaled in the same pass — the capture
            // intent hands back a full-resolution frame that /presigned refuses outright.
            val stamp = photoStamp()
            val photo = withContext(Dispatchers.IO) { AttendancePhoto.prepareForUpload(bytes, stamp) }

            // Persist a durable copy first, regardless of connectivity — this is the source of truth
            // for the offline queue (a presigned key stages for only ~24h, the file doesn't expire).
            val localPath = withContext(Dispatchers.IO) { photoFileStore.save(photo) }
            _uiState.update { it.copy(localPhotoFilePath = localPath) }

            val reqPresigned = CreatePresigned(
                fileName = fileName,
                fileSize = photo.size.toLong(),
                type = AttendancePhoto.PRESIGNED_TYPE,
                fileType = AttendancePhoto.MIME_TYPE
            )

            createPresignedUrlUseCase(reqPresigned).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {}
                    is Resource.Success -> {
                        val uploadUrl = resource.data?.uploadUrl
                        // The punch request wants the raw S3 `key` (photoKey), never a URL —
                        // unlike every other upload flow in this app, which sends `previewUrl`.
                        val key = resource.data?.key
                        if (uploadUrl != null && key != null) {
                            val uploadSuccess = uploadFileToUrl(uploadUrl, photo, AttendancePhoto.MIME_TYPE)
                            if (uploadSuccess) {
                                _uiState.update { it.copy(isUploadingPhoto = false, uploadedPhotoKey = key) }
                                _effect.trySend(AttendanceEffect.ShowToast("Foto berhasil diupload", ToastType.SUCCESS))
                            } else {
                                _uiState.update { it.copy(isUploadingPhoto = false) }
                                _effect.trySend(AttendanceEffect.ShowToast("Foto tersimpan, akan diunggah otomatis saat online", ToastType.WARNING))
                            }
                        } else {
                            _uiState.update { it.copy(isUploadingPhoto = false) }
                            _effect.trySend(AttendanceEffect.ShowToast("Foto tersimpan, akan diunggah otomatis saat online", ToastType.WARNING))
                        }
                    }
                    is Resource.Error -> {
                        // Offline is genuinely recoverable — the photo already survives on disk via
                        // `localPhotoFilePath`, and a submit from here queues and replays it.
                        //
                        // A refusal is not, and used to wear the same reassuring wording: the reader
                        // was told the photo was safe, then the punch was refused for missing
                        // evidence with no way to connect the two. It reads as an error now, and
                        // submitPunch refuses to send a punch this would doom.
                        _uiState.update { it.copy(isUploadingPhoto = false) }
                        if (resource.isOffline) {
                            _effect.trySend(
                                AttendanceEffect.ShowToast(
                                    "Foto tersimpan, akan diunggah otomatis saat online",
                                    ToastType.WARNING
                                )
                            )
                        } else {
                            _effect.trySend(
                                AttendanceEffect.ShowToast(
                                    resource.message ?: "Gagal menyiapkan upload foto",
                                    ToastType.ERROR
                                )
                            )
                        }
                    }
                    is Resource.Idle -> {}
                }
            }
        }
    }

    /**
     * The stamp for a photo taken now: the school's time and the freshest fix the screen holds.
     *
     * A photo taken before the first fix landed waits for one, because a stamp without coordinates
     * is half the evidence the rule asks for. Only when no fix can be had at all is it stamped with
     * the time alone — the punch itself cannot be sent without a location anyway.
     */
    private suspend fun photoStamp(): String {
        val state = _uiState.value
        var latitude = state.latitude
        var longitude = state.longitude
        if (latitude == null || longitude == null) {
            (locationService.getCurrentLocation() as? Resource.Success)?.data?.let { fix ->
                latitude = fix.latitude
                longitude = fix.longitude
            }
        }
        return AttendancePhotoStamp.text(nowInSchoolZone(), latitude, longitude)
    }

    /**
     * One more attempt at staging the photo, right before submit — a photo captured offline only got
     * a local file, no key yet.
     *
     * Returns why the server refused it, or null when it succeeded or merely couldn't be reached.
     * The distinction is what [submitPunch] needs: a refusal will be refused identically on replay,
     * so the punch must not be sent or queued, while an unreachable server is exactly what the
     * offline queue exists for.
     */
    private suspend fun retryPendingPhotoUpload(localPath: String): String? {
        val file = java.io.File(localPath)
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        val reqPresigned = CreatePresigned(
            fileName = file.name,
            fileSize = bytes.size.toLong(),
            type = AttendancePhoto.PRESIGNED_TYPE,
            fileType = AttendancePhoto.MIME_TYPE
        )
        val presignedResource = createPresignedUrlUseCase(reqPresigned).first { it !is Resource.Loading }
        if (presignedResource is Resource.Error) {
            return if (presignedResource.isOffline) null else presignedResource.message ?: "Foto gagal diunggah"
        }
        val presigned = (presignedResource as? Resource.Success)?.data ?: return null
        val uploadUrl = presigned.uploadUrl ?: return null
        val key = presigned.key ?: return null
        if (uploadFileToUrl(uploadUrl, bytes, AttendancePhoto.MIME_TYPE)) {
            _uiState.update { it.copy(uploadedPhotoKey = key) }
        }
        return null
    }

    private suspend fun uploadFileToUrl(url: String, file: ByteArray, mimeType: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val contentType = mimeType.ifEmpty { "application/octet-stream" }
                val requestBody = file.toRequestBody(contentType.toMediaTypeOrNull())
                val request = Request.Builder()
                    .url(url)
                    .put(requestBody)
                    .addHeader("Content-Type", contentType)
                    .build()
                uploadOkHttpClient.newCall(request).execute().use { it.isSuccessful }
            } catch (e: Exception) {
                false
            }
        }
}

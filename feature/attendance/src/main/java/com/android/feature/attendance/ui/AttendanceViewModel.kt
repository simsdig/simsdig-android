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

class AttendanceViewModel(
    private val locationService: LocationService,
    private val clockInUseCase: ClockInUseCase,
    private val clockOutUseCase: ClockOutUseCase,
    private val getAttendanceConfigUseCase: GetAttendanceConfigUseCase,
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

    // Buffered: every emission is a trySend from a place that cannot suspend.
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

        private const val LEAVE_WINDOW_DAYS = 93L
        private const val LEAVE_PAGE_SIZE = 100

        internal fun leaveRangeLabel(from: LocalDate, to: LocalDate): String = when {
            from == to -> from.format(WEEKDAY_DAY_MONTH_YEAR)
            from.year == to.year && from.month == to.month -> "${from.format(DAY)} – ${to.format(DAY_MONTH_YEAR)}"
            else -> "${from.format(DAY_MONTH_YEAR)} – ${to.format(DAY_MONTH_YEAR)}"
        }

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

        private const val TODAY_RECORD_LIMIT = 5
    }

    // Offset applied on the monotonic clock for the live ticker, never the raw wall clock.
    private var serverTimeOffsetMillis: Long = 0L

    private var clockAnchor: ClockReading? = null
    private var serverMillisAtAnchor: Long? = null

    private var displayZoneId: ZoneId = ZoneId.of(DEFAULT_TIMEZONE)

    init {
        loadIdentity()
        resumeQueuedPunches()
        viewModelScope.launch {
            loadConfig()
            launch { loadWeek() }
            refreshTodayEvidence()
        }
        startClock()
    }

    private fun resumeQueuedPunches() {
        viewModelScope.launch {
            runCatching { offlineQueueStore.getAll() }
                .onSuccess { pending -> if (pending.isNotEmpty()) offlineScheduler.scheduleReplay() }
                .onFailure { e -> Log.w(TAG, "Could not check the offline punch queue", e) }
        }
    }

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

    private suspend fun refreshTodayEvidence() {
        val today = nowInSchoolZone().toLocalDate().toString()
        val slotId = _uiState.value.activeSlot?.slotId

        refreshFailedPunches()
        refreshQueuedPunches(today, slotId)

        runCatching {
            evidenceStore.pruneOtherDates(today)
            evidenceStore.getForDate(today)
        }.onSuccess { local ->
            // Without a slot to filter by, keep the entry: the config may not have landed yet.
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
                    is Resource.Error -> Log.w(TAG, "Today's record unavailable: ${resource.message}")
                    else -> {}
                }
            }
        syncPeriodicReminders()
    }

    private suspend fun refreshFailedPunches() {
        runCatching { failedPunchStore.getAll() }
            .onSuccess { failures -> _uiState.update { it.copy(failedPunches = failures) } }
            .onFailure { e -> Log.w(TAG, "Failed-punch records unavailable", e) }
    }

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

    private var leaveRun: List<String> = emptyList()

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

    private suspend fun sweepOrphanedPhotos(todayEvidence: List<AttendancePunchEvidence>) {
        runCatching {
            // Keep files of every account: sweeping on the current account's view alone would delete another's queued photo.
            val keep = buildSet {
                todayEvidence.forEach { entry -> entry.photoFilePath?.let(::add) }
                evidenceStore.getAllForEveryUser().forEach { entry -> entry.photoFilePath?.let(::add) }
                offlineQueueStore.getAllForEveryUser().forEach { entry -> entry.localPhotoFilePath?.let(::add) }
                failedPunchStore.getAllForEveryUser().forEach { entry -> entry.photoFilePath?.let(::add) }
                _uiState.value.localPhotoFilePath?.let(::add)
            }
            photoFileStore.deleteUnreferenced(keep)
        }.onFailure { e ->
            Log.w(TAG, "Photo sweep skipped", e)
        }
    }

    /** Re-fetches config only when the first attempt left nothing on screen; a second concurrent fetch races the first. */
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

    private fun performRefresh() {
        if (_uiState.value.isRefreshing) return

        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val configJob = launch { loadConfig() }
            val locationJob = launch { refreshLocation() }
            configJob.join()
            val weekJob = launch { loadWeek() }
            locationJob.join()
            weekJob.join()
            refreshTodayEvidence()
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    private var configRequestId: Long = 0

    private data class ConfirmedPunch(
        val slotId: String,
        val date: String,
        val checkInAt: String?,
        val checkOutAt: String?
    )

    private var confirmedPunch: ConfirmedPunch? = null

    private suspend fun loadConfig(suppressFailureToast: Boolean = false) {
        val requestId = ++configRequestId
        _uiState.update { it.copy(isLoading = true) }
        getAttendanceConfigUseCase().collect { resource ->
            if (requestId != configRequestId) return@collect
            when (resource) {
                is Resource.Loading -> {}
                is Resource.Success -> {
                    resource.data?.let { applyConfig(it) }
                    _uiState.update { it.copy(isLoading = false, hasLoadedConfig = true, configError = null, savedDataTime = null) }
                }
                is Resource.Error -> {
                    if (openedFromSavedConfig(resource, requestId)) return@collect
                    val message = resource.message ?: "Gagal memuat data presensi"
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

    private suspend fun openedFromSavedConfig(failure: Resource.Error<AttendanceConfig>, requestId: Long): Boolean {
        if (!failure.isOffline || _uiState.value.config != null) return false

        val saved = runCatching { getAttendanceConfigUseCase.saved() }
            .onFailure { e -> Log.w(TAG, "Saved config unavailable", e) }
            .getOrNull()
            ?: return false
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
        val savedAt = Instant.ofEpochMilli(saved.receivedAt.wallMillis).atZone(displayZoneId).format(DISPLAY_TIME)
        _uiState.update { it.copy(isLoading = false, hasLoadedConfig = true, configError = null, savedDataTime = savedAt) }
        updateInitialLoadingState()
        return true
    }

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

    private suspend fun loadWeek() {
        val today = nowInSchoolZone().toLocalDate()
        when (val resource = getAttendanceWeekUseCase(today)) {
            is Resource.Success -> resource.data?.let { week -> _uiState.update { it.copy(week = week) } }
            is Resource.Error -> Log.w(TAG, "Weekly schedule unavailable: ${resource.message}")
            else -> {}
        }
    }

    private fun applyConfig(config: AttendanceConfig, receivedAt: ClockReading? = null) {
        val serverMillis = runCatching { Instant.parse(config.serverTime).toEpochMilli() }.getOrNull()
        if (receivedAt == null) {
            serverTimeOffsetMillis = serverMillis?.let { it - System.currentTimeMillis() } ?: 0L
            clockAnchor = deviceClock.read()
        } else {
            serverTimeOffsetMillis = serverMillis?.let { it - receivedAt.wallMillis } ?: 0L
            clockAnchor = receivedAt
        }
        serverMillisAtAnchor = serverMillis

        displayZoneId = safeZoneId(config.timeZone)

        if (config.slots.size > 1) {
            Log.w(
                TAG,
                "applyConfig(): server returned ${config.slots.size} slots " +
                    "(${config.slots.joinToString { "${it.code}:${it.kind}:${it.state}" }}) — " +
                    "picking the most actionable one instead of index 0"
            )
        }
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

    /** Dropped once its date passes so it cannot leak onto tomorrow's slot in a long-lived process. */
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
     * Fills nulls only, so the value shown is always one the server issued; a config stamp always wins.
     * Having to fill anything means check-out and /me/config disagree server-side, so it is logged.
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

    private fun applyConfirmedPunch(slot: AttendanceSlot, record: AttendanceRecord, isCheckIn: Boolean) {
        val stamp = (if (isCheckIn) record.checkInAt else record.checkOutAt) ?: return

        val slotId = record.slotId.takeIf { it.isNotBlank() } ?: slot.slotId
        if (slotId != slot.slotId) {
            Log.e(
                TAG,
                "Punch came back attributed to slot $slotId but was sent for ${slot.slotId} — " +
                    "trusting the server's attribution, leaving the on-screen slot alone"
            )
        }

        // A departure response also carries checkInAt; a partial response must not erase the other gate's stamp.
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

        val isInsideZone = !ZoneDetector.isGeofenceEnforced(slot, config.zones) ||
            ZoneDetector.isInsideAnyZone(latitude, longitude, config.zones)

        _uiState.update { it.copy(isUserInsideZone = isInsideZone) }

        updateButtonStates()
    }

    private fun updateButtonStates() {
        val state = _uiState.value
        val slot = state.activeSlot
        val hasValidLocation = state.locationState == LocationFetchState.Success && !state.isMockLocationDetected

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
                        nowSecondOfDay = now.toLocalTime().toSecondOfDay()
                    )
                }
                delay(1000)
            }
        }
    }

    private fun safeZoneId(timezone: String): ZoneId =
        runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.of(DEFAULT_TIMEZONE) }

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
        if (state.isSubmitting || state.isPeriodicSubmitting) return
        val slot = state.activeSlot
        val hasValidLocation = state.locationState == LocationFetchState.Success && !state.isMockLocationDetected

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

        val isEligibleToClockOut = hasValidLocation && slot?.state == SlotState.CHECK_OUT

        if (slot == null || !isEligibleToClockOut) {
            _effect.trySend(AttendanceEffect.ShowToast(clockOutDisabledMessage(state), ToastType.ERROR))
            return
        }

        if (state.isMockLocationDetected) {
            handleMockLocationBlocked(state.locationErrorMessage)
            return
        }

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

            // Retry the upload once so the fast path (a key sent directly) wins over the offline queue.
            val localPhotoPath = _uiState.value.localPhotoFilePath
            val photoRefusal = if (_uiState.value.uploadedPhotoKey == null && localPhotoPath != null) {
                retryPendingPhotoUpload(localPhotoPath)
            } else {
                null
            }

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
                        val stamp = if (isCheckIn) record?.checkInAt else record?.checkOutAt
                        val acceptedButUnrecorded = record != null && !record.alreadyPresent && stamp == null
                        if (acceptedButUnrecorded) {
                            Log.e(
                                TAG,
                                "Punch accepted without a ${if (isCheckIn) "checkInAt" else "checkOutAt"}: " +
                                    "slotId=${slot.slotId} clientRequestId=${request.clientRequestId} record=$record"
                            )
                        } else {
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
                        // Raise the lateness dialog only for a punch that changed something; alreadyPresent or unrecorded must not repeat it.
                        if (record?.isLate == true && !record.alreadyPresent && !acceptedButUnrecorded) {
                            _effect.trySend(AttendanceEffect.ShowLateWarningDialog(record.lateMinutes))
                        }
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
                            viewModelScope.launch { offlineScheduler.scheduleReplay() }
                            _uiState.update {
                                it.copy(
                                    capturedPhotoUri = null,
                                    uploadedPhotoKey = null,
                                    localPhotoFilePath = null,
                                    memo = ""
                                )
                            }
                            refreshQueuedPunches(nowInSchoolZone().toLocalDate().toString(), request.slotId)
                            _effect.trySend(
                                AttendanceEffect.ShowToast(
                                    "Tidak ada koneksi internet. Presensi tersimpan di perangkat dan akan dikirim " +
                                        "otomatis saat koneksi kembali.",
                                    ToastType.WARNING
                                )
                            )
                        } else {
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

    private fun punchNotRecordedMessage(isCheckIn: Boolean): String {
        val noun = if (isCheckIn) "masuk" else _uiState.value.role.checkOutNoun
        return "Server menerima presensi $noun, tapi belum mencatat jamnya. " +
            "Coba muat ulang halaman ini — kalau jamnya tetap kosong, hubungi admin sekolah."
    }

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

            val stamp = photoStamp()
            val photo = withContext(Dispatchers.IO) { AttendancePhoto.prepareForUpload(bytes, stamp) }

            // Persist a durable photo copy first: the presigned key stages for only ~24h, the file does not expire.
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
                        // The punch request wants the raw S3 key, never a URL.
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
     * Returns why the server refused, or null on success or unreachable. A refusal repeats on replay, so the punch
     * must not be sent or queued; an unreachable server is what the offline queue is for.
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

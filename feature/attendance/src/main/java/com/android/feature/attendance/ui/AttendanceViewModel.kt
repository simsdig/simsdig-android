package com.android.feature.attendance.ui

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.session.SessionRepository
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendancePunchRequest
import com.android.feature.attendance.domain.model.AttendanceReason
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.LocationData
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.usecase.ClockInUseCase
import com.android.feature.attendance.domain.usecase.ClockOutUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.attendance.domain.usecase.LateTolerance
import com.android.feature.attendance.domain.usecase.ZoneDetector
import com.android.feature.attendance.data.local.AttendanceOfflineQueueStore
import com.android.feature.attendance.data.local.AttendancePendingPunch
import com.android.feature.attendance.util.AttendancePhotoFileStore
import com.android.feature.attendance.util.LocationService
import com.android.feature.attendance.worker.AttendanceOfflineScheduler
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
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * MVVM (blueprint §3): one-off signals stay on the [AttendanceEffect] Channel, [AttendanceScreen]
 * wires the public functions into an [AttendanceActions] holder for the stateless
 * [AttendanceContent]. Rebuilt for the Core attendance rework (AND-60): every rule the app used to
 * compute client-side (time windows, lateness, zone type) is now decided server-side and handed
 * back as [AttendanceSlot.state] — this class only reads that state and renders it.
 */
class AttendanceViewModel(
    private val locationService: LocationService,
    private val clockInUseCase: ClockInUseCase,
    private val clockOutUseCase: ClockOutUseCase,
    private val getAttendanceConfigUseCase: GetAttendanceConfigUseCase,
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val uploadOkHttpClient: OkHttpClient,
    private val sessionRepository: SessionRepository,
    private val photoFileStore: AttendancePhotoFileStore,
    private val offlineQueueStore: AttendanceOfflineQueueStore,
    private val offlineScheduler: AttendanceOfflineScheduler
) : ViewModel() {

    private val _uiState = MutableStateFlow(AttendanceUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AttendanceEffect>()
    val effect = _effect.receiveAsFlow()

    companion object {
        private const val TAG = "AttendanceViewModel"
        private val DEFAULT_TIMEZONE = TimeZone.getDefault().id
    }

    // Server-time trust: an offset captured once per config fetch, applied on top of the
    // device's monotonic clock for the live per-second ticker — never the raw device wall clock.
    private var serverTimeOffsetMillis: Long = 0L

    init {
        loadUserType()
        loadConfig()
        startClock()
    }

    private fun loadUserType() {
        viewModelScope.launch {
            try {
                val userType = sessionRepository.getCachedUserType()
                _uiState.update { it.copy(userType = userType) }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load userType", e)
            }
        }
    }

    // ---- Public intents (were MVI events) ------------------------------------

    fun loadAttendanceStatus() = loadConfig()

    fun retryLocation() = fetchLocation()

    fun clockIn() = performClockIn()

    fun clockOut() = performClockOut()

    fun onMemoChanged(memo: String) {
        _uiState.update { it.copy(memo = memo, draftNote = memo) }
    }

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
                locationState = LocationFetchState.Error,
                locationErrorMessage = "Izin lokasi diperlukan untuk presensi"
            )
        }
        updateInitialLoadingState()
    }

    fun dismissMockLocationDialog() {
        _uiState.update { it.copy(showMockLocationDialog = false) }
    }

    fun onReasonSelected(reason: AttendanceReason) {
        _uiState.update { it.copy(draftReason = reason) }
    }

    fun onReasonPickerNoteChanged(note: String) {
        _uiState.update { it.copy(draftNote = note) }
    }

    fun onReasonPickerConfirmed() {
        val draftReason = _uiState.value.draftReason
        val draftNote = _uiState.value.draftNote
        when {
            draftReason == null -> _effect.trySend(
                AttendanceEffect.ShowToast("Pilih alasan presensi terlebih dahulu", ToastType.WARNING)
            )
            draftReason.requiresEvidence && draftNote.isBlank() -> _effect.trySend(
                AttendanceEffect.ShowToast("Keterangan wajib diisi", ToastType.WARNING)
            )
            else -> {
                _uiState.update {
                    it.copy(
                        selectedReason = draftReason,
                        memo = draftNote,
                        showReasonPicker = false
                    )
                }
                updateButtonStates()
                performClockIn()
            }
        }
    }

    fun onReasonPickerDismissed() {
        _uiState.update {
            it.copy(
                showReasonPicker = false,
                draftReason = it.selectedReason,
                draftNote = it.memo
            )
        }
    }

    fun refresh() = performRefresh()

    // --------------------------------------------------------------------------

    private fun performRefresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val configJob = launch { loadConfig() }
            val locationJob = launch { fetchLocation() }
            configJob.join()
            locationJob.join()
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    private fun loadConfig() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            getAttendanceConfigUseCase().collect { resource ->
                when (resource) {
                    is Resource.Loading -> {}
                    is Resource.Success -> {
                        resource.data?.let { applyConfig(it) }
                        _uiState.update { it.copy(isLoading = false, hasLoadedConfig = true) }
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isLoading = false, hasLoadedConfig = true) }
                        _effect.trySend(
                            AttendanceEffect.ShowToast(
                                resource.message ?: "Gagal memuat data presensi",
                                ToastType.ERROR
                            )
                        )
                    }
                    is Resource.Idle -> {}
                }
                updateInitialLoadingState()
            }
        }
    }

    private fun applyConfig(config: AttendanceConfig) {
        serverTimeOffsetMillis = runCatching {
            Instant.parse(config.serverTime).toEpochMilli() - System.currentTimeMillis()
        }.getOrDefault(0L)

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
        val slot = config.slots.firstOrNull {
            it.kind == SlotKind.DAILY && (it.state == SlotState.CHECK_IN || it.state == SlotState.CHECK_OUT)
        } ?: config.slots.firstOrNull { it.kind == SlotKind.DAILY } ?: config.slots.firstOrNull()

        _uiState.update {
            it.copy(
                config = config,
                activeSlot = slot,
                hasClockedIn = slot?.checkInAt != null,
                hasClockedOut = slot?.checkOutAt != null,
                clockInTime = slot?.checkInAt?.extractTime(),
                clockOutTime = slot?.checkOutAt?.extractTime(),
                isWithinClockInWindow = slot?.state == SlotState.CHECK_IN,
                isWithinClockOutWindow = slot?.state == SlotState.CHECK_OUT,
                hasEnteredClockOutPeriod = slot?.state == SlotState.CHECK_OUT
            )
        }

        val state = _uiState.value
        val lat = state.latitude
        val lng = state.longitude
        if (lat != null && lng != null) {
            updateZoneStatus(lat, lng)
        } else {
            updateButtonStates()
        }
    }

    private fun updateZoneStatus(latitude: Double, longitude: Double) {
        val state = _uiState.value
        val config = state.config ?: return
        val slot = state.activeSlot

        val userLocation = LocationData(
            latitude = latitude,
            longitude = longitude,
            accuracy = state.accuracy ?: 50f,
            timestamp = System.currentTimeMillis()
        )

        val isInsideZone = slot?.requiresGeofence == false ||
            ZoneDetector.isInsideAnyZone(userLocation, config.zones)

        _uiState.update {
            val nextSelectedReason = if (isInsideZone) null else it.selectedReason
            it.copy(
                isUserInsideZone = isInsideZone,
                selectedReason = nextSelectedReason,
                draftReason = if (isInsideZone) null else it.draftReason,
                showReasonPicker = false
            )
        }

        updateButtonStates()
    }

    private fun updateButtonStates() {
        val state = _uiState.value
        val slot = state.activeSlot
        val hasValidLocation = state.locationState == LocationFetchState.Success && !state.isMockLocationDetected

        val isClockInEnabled = hasValidLocation &&
            slot?.state == SlotState.CHECK_IN &&
            (state.isUserInsideZone || state.selectedReason != null)

        val isClockOutEnabled = hasValidLocation &&
            slot?.state == SlotState.CHECK_OUT &&
            (state.isUserInsideZone || slot.requiresGeofence == false)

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
                val state = _uiState.value
                val zoneId = safeZoneId(state.config?.timeZone ?: DEFAULT_TIMEZONE)
                val now = ZonedDateTime.ofInstant(
                    Instant.ofEpochMilli(System.currentTimeMillis() + serverTimeOffsetMillis),
                    zoneId
                )
                _uiState.update {
                    it.copy(
                        currentDate = now.format(dateFormatter),
                        currentTime = now.format(timeFormatter),
                        activeCountdownText = buildCountdownText(state, now)
                    )
                }
                delay(1000)
            }
        }
    }

    /** Formats a readable countdown to the window's own server-supplied close time — display only, not a rule. */
    private fun buildCountdownText(state: AttendanceUiState, now: ZonedDateTime): String? {
        val slot = state.activeSlot ?: return null
        val closeAt = when (slot.state) {
            SlotState.CHECK_IN -> slot.window.checkInCloseAt
            SlotState.CHECK_OUT -> slot.window.checkOutCloseAt
            else -> null
        } ?: return null

        val closeTime = runCatching {
            LocalTime.parse(closeAt, DateTimeFormatter.ofPattern("HH:mm"))
        }.getOrNull() ?: return null

        val remainingSeconds = closeTime.toSecondOfDay() - now.toLocalTime().toSecondOfDay()
        if (remainingSeconds < 0) return null

        val label = if (slot.state == SlotState.CHECK_OUT) "Sisa waktu presensi keluar" else "Sisa waktu presensi masuk"
        return "$label: ${String.format(Locale.US, "%02d:%02d", remainingSeconds / 60, remainingSeconds % 60)}"
    }

    private fun safeZoneId(timezone: String): ZoneId =
        runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.of(DEFAULT_TIMEZONE) }

    fun fetchLocation() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    locationState = LocationFetchState.Fetching,
                    showMockLocationDialog = false,
                    locationErrorMessage = null
                )
            }

            when (val result = locationService.getCurrentLocation()) {
                is Resource.Success -> {
                    val location = result.data ?: return@launch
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
    }

    private fun performClockIn() {
        val state = _uiState.value
        val slot = state.activeSlot
        val hasValidLocation = state.locationState == LocationFetchState.Success && !state.isMockLocationDetected

        // Deliberately NOT the same gate as `isClockInEnabled`: that flag also requires being
        // inside the zone (or a reason already picked), which would make the "outside zone → open
        // picker" branch below unreachable on the very first tap that needs it.
        val isEligibleToClockIn = hasValidLocation && slot?.state == SlotState.CHECK_IN

        if (slot == null || !isEligibleToClockIn) {
            _effect.trySend(AttendanceEffect.ShowToast(clockInDisabledMessage(state), ToastType.ERROR))
            return
        }

        if (state.isMockLocationDetected) {
            handleMockLocationBlocked(state.locationErrorMessage)
            return
        }

        // Outside zone with no reason chosen yet → open the picker instead of proceeding.
        if (!state.isUserInsideZone && state.selectedReason == null) {
            _uiState.update { it.copy(showReasonPicker = true, draftReason = null, draftNote = "") }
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
        val slot = state.activeSlot

        if (slot == null || !state.isClockOutEnabled) {
            _effect.trySend(AttendanceEffect.ShowToast(clockOutDisabledMessage(state), ToastType.ERROR))
            return
        }

        if (state.isMockLocationDetected) {
            handleMockLocationBlocked(state.locationErrorMessage)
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

            // A photo captured while offline never got a key — if connectivity is back by the
            // time the user actually taps submit, retry the upload once so the fast path (a key
            // sent directly) still wins over deferring to the offline queue.
            val localPhotoPath = _uiState.value.localPhotoFilePath
            if (_uiState.value.uploadedPhotoKey == null && localPhotoPath != null) {
                retryPendingPhotoUpload(localPhotoPath)
            }

            val state = _uiState.value
            val request = AttendancePunchRequest(
                slotId = slot.slotId,
                latitude = freshLocation.latitude,
                longitude = freshLocation.longitude,
                accuracyMeters = freshLocation.accuracy,
                photoKey = state.uploadedPhotoKey,
                reasonCode = state.selectedReason?.code,
                note = state.memo.ifBlank { null },
                clientRequestId = UUID.randomUUID().toString()
            )

            val resultFlow = if (isCheckIn) clockInUseCase(request) else clockOutUseCase(request)
            resultFlow.collect { resource ->
                when (resource) {
                    is Resource.Loading -> {}
                    is Resource.Success -> {
                        val record = resource.data
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                lateMinutes = record?.lateMinutes ?: 0,
                                lateMessage = if (record?.isLate == true) LateTolerance.generateLateMessage(record.lateMinutes) else "",
                                checkInMemo = if (isCheckIn) (record?.note ?: it.memo.ifBlank { null }) else it.checkInMemo,
                                checkOutMemo = if (!isCheckIn) (record?.note ?: it.memo.ifBlank { null }) else it.checkOutMemo,
                                capturedPhotoUri = null,
                                uploadedPhotoKey = null,
                                localPhotoFilePath = null,
                                memo = "",
                                selectedReason = null,
                                draftReason = null,
                                draftNote = ""
                            )
                        }
                        val verb = if (isCheckIn) "masuk" else "keluar"
                        val timeText = (if (isCheckIn) record?.checkInAt else record?.checkOutAt)?.extractTime()
                        val successMessage = if (timeText != null) "Berhasil presensi $verb pada $timeText" else "Berhasil presensi $verb"
                        _effect.trySend(AttendanceEffect.ShowToast(successMessage, ToastType.SUCCESS))
                        if (record?.isLate == true) {
                            _effect.trySend(AttendanceEffect.ShowLateWarningDialog(record.lateMinutes))
                        }
                        loadConfig()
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
                                    reasonCode = request.reasonCode,
                                    note = request.note,
                                    localPhotoFilePath = state.localPhotoFilePath,
                                    queuedAtEpochMillis = System.currentTimeMillis()
                                )
                            )
                            offlineScheduler.scheduleReplay()
                            _uiState.update {
                                it.copy(
                                    capturedPhotoUri = null,
                                    uploadedPhotoKey = null,
                                    localPhotoFilePath = null,
                                    memo = "",
                                    selectedReason = null,
                                    draftReason = null,
                                    draftNote = ""
                                )
                            }
                            _effect.trySend(
                                AttendanceEffect.ShowToast(
                                    "Tidak ada koneksi. Presensi disimpan dan akan dikirim otomatis saat online.",
                                    ToastType.WARNING
                                )
                            )
                        } else {
                            _effect.trySend(
                                AttendanceEffect.ShowToast(resource.message ?: "Gagal melakukan presensi", ToastType.ERROR)
                            )
                        }
                    }
                    is Resource.Idle -> {}
                }
            }
        }
    }

    /** Parses an ISO 8601 UTC timestamp and formats it as local time (HH:mm). */
    private fun String.extractTime(): String? {
        return try {
            val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
            inputFormat.timeZone = TimeZone.getTimeZone("UTC")
            val outputFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
            outputFormat.timeZone = TimeZone.getDefault()
            val date = inputFormat.parse(this)
            date?.let { outputFormat.format(it) }
        } catch (e: Exception) {
            try {
                val fallbackFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault())
                fallbackFormat.timeZone = TimeZone.getTimeZone("UTC")
                val outputFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
                outputFormat.timeZone = TimeZone.getDefault()
                val date = fallbackFormat.parse(this)
                date?.let { outputFormat.format(it) }
            } catch (e2: Exception) {
                null
            }
        }
    }

    private fun clockInDisabledMessage(state: AttendanceUiState): String {
        return when {
            state.isMockLocationDetected -> LocationService.MOCK_LOCATION_ERROR_MESSAGE
            state.locationState != LocationFetchState.Success -> state.locationErrorMessage ?: "Lokasi belum tersedia"
            state.hasClockedIn -> "Anda sudah presensi masuk hari ini"
            state.activeSlot?.state == SlotState.CLOSED -> "Presensi masuk sudah ditutup"
            state.activeSlot?.state == SlotState.NOT_OPEN -> "Presensi masuk belum dibuka"
            !state.isUserInsideZone && state.selectedReason == null -> "Anda di luar zona. Pilih alasan terlebih dahulu"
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
            !state.isUserInsideZone -> "Anda di luar zona presensi"
            else -> "Presensi keluar tidak dapat dilakukan saat ini"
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
        // Persist a durable copy first, regardless of connectivity — this is the source of truth
        // for the offline queue (a presigned key stages for only ~24h, the file doesn't expire).
        val localPath = photoFileStore.save(bytes)
        _uiState.update { it.copy(localPhotoFilePath = localPath) }

        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingPhoto = true) }

            val reqPresigned = CreatePresigned(
                fileName = fileName,
                fileSize = bytes.size.toLong(),
                type = "ATTENDANCE",
                fileType = "image/jpeg"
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
                            val uploadSuccess = uploadFileToUrl(uploadUrl, bytes, "image/jpeg")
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
                        // Even on failure (typically offline) the photo already survives on disk
                        // via `localPhotoFilePath` — a subsequent offline submit still queues fine.
                        _uiState.update { it.copy(isUploadingPhoto = false) }
                        val message = if (resource.isOffline) {
                            "Foto tersimpan, akan diunggah otomatis saat online"
                        } else {
                            resource.message ?: "Gagal menyiapkan upload foto"
                        }
                        _effect.trySend(AttendanceEffect.ShowToast(message, ToastType.WARNING))
                    }
                    is Resource.Idle -> {}
                }
            }
        }
    }

    /** Best-effort, silent retry right before submit — a photo captured offline only got a local file, no key yet. */
    private suspend fun retryPendingPhotoUpload(localPath: String) {
        val bytes = runCatching { java.io.File(localPath).readBytes() }.getOrNull() ?: return
        val reqPresigned = CreatePresigned(
            fileName = java.io.File(localPath).name,
            fileSize = bytes.size.toLong(),
            type = "ATTENDANCE",
            fileType = "image/jpeg"
        )
        val presignedResource = createPresignedUrlUseCase(reqPresigned).first { it !is Resource.Loading }
        val presigned = (presignedResource as? Resource.Success)?.data ?: return
        val uploadUrl = presigned.uploadUrl ?: return
        val key = presigned.key ?: return
        if (uploadFileToUrl(uploadUrl, bytes, "image/jpeg")) {
            _uiState.update { it.copy(uploadedPhotoKey = key) }
        }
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

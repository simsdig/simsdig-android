package com.android.coreapp.ui.screen.attendance

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.coreapp.ui.components.ToastType
import com.android.coreapp.utils.LocationService
import com.android.domain.common.Constant
import com.android.domain.common.Resource
import com.android.domain.model.attendance.AttendanceMethod
import com.android.domain.model.attendance.ClockRequest
import com.android.domain.model.attendance.DaySchedule
import com.android.domain.model.attendance.LocationData
import com.android.domain.model.letter.CreatePresigned
import com.android.domain.usecase.attendance.ClockInUseCase
import com.android.domain.usecase.attendance.ClockOutUseCase
import com.android.domain.usecase.attendance.GetAttendanceRecordsUseCase
import com.android.domain.usecase.attendance.LateTolerance
import com.android.domain.usecase.attendance.TimeWindowValidator
import com.android.domain.usecase.attendance.ZoneDetector
import com.android.domain.usecase.letter.CreatePresignedUrlUseCase
import com.android.domain.repository.AttendanceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import com.android.domain.repository.SessionRepository
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class AttendanceViewModel(
    private val locationService: LocationService,
    private val clockInUseCase: ClockInUseCase,
    private val clockOutUseCase: ClockOutUseCase,
    private val getAttendanceRecordsUseCase: GetAttendanceRecordsUseCase,
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val attendanceRepository: AttendanceRepository,
    private val uploadOkHttpClient: OkHttpClient,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AttendanceUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AttendanceEffect>()
    val effect = _effect.receiveAsFlow()

    companion object {
        private const val TAG = "AttendanceViewModel"
        private val DEFAULT_TIMEZONE = TimeZone.getDefault().id
    }

    private var previousClockInWindow = false
    private var previousClockOutWindow = false

    init {
        startClock()
        loadUserTypeAndSettings()
    }

    private fun loadUserTypeAndSettings() {
        viewModelScope.launch {
            try {
                val userType = sessionRepository.getCachedUserType()
                _uiState.update { it.copy(userType = userType) }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load userType", e)
            }
            onEvent(AttendanceEvent.LoadSettings)
        }
    }

    fun onEvent(event: AttendanceEvent) {
        when (event) {
            is AttendanceEvent.LoadAttendanceStatus -> loadTodayStatus()
            is AttendanceEvent.LoadSettings -> loadSettings()
            is AttendanceEvent.FetchLocation -> fetchLocation()
            is AttendanceEvent.RetryLocation -> fetchLocation()
            is AttendanceEvent.ClockIn -> performClockIn()
            is AttendanceEvent.ClockOut -> performClockOut()
            is AttendanceEvent.OnMemoChanged -> _uiState.update { it.copy(memo = event.memo, draftMemo = event.memo) }
            is AttendanceEvent.OnPhotoCaptured -> _uiState.update { it.copy(capturedPhotoUri = event.uri) }
            is AttendanceEvent.OnPhotoReadyForUpload -> uploadPhoto(event.bytes, event.fileName)
            is AttendanceEvent.OnRemovePhoto -> _uiState.update {
                it.copy(capturedPhotoUri = null, uploadedPhotoUrl = null)
            }
            is AttendanceEvent.OnCameraUnavailable -> _uiState.update { it.copy(isCameraAvailable = false) }
            is AttendanceEvent.OnLocationPermissionDenied -> {
                _uiState.update {
                    it.copy(
                        hasLoadedLocation = true,
                        locationState = LocationFetchState.Error,
                        locationErrorMessage = "Izin lokasi diperlukan untuk presensi"
                    )
                }
                updateInitialLoadingState()
            }
            is AttendanceEvent.DismissMockLocationDialog -> _uiState.update {
                it.copy(showMockLocationDialog = false)
            }
            is AttendanceEvent.OnStatusSelected -> {
                _uiState.update { it.copy(draftStatus = event.status) }
                updateButtonStates()
            }
            is AttendanceEvent.OnStatusPickerNoteChanged -> _uiState.update { it.copy(draftMemo = event.note) }
            is AttendanceEvent.OnStatusPickerConfirmed -> {
                val draftStatus = _uiState.value.draftStatus
                val draftMemo = _uiState.value.draftMemo
                when {
                    draftStatus == null -> _effect.trySend(
                        AttendanceEffect.ShowToast("Pilih status presensi terlebih dahulu", ToastType.WARNING)
                    )
                    draftMemo.isBlank() -> _effect.trySend(
                        AttendanceEffect.ShowToast("Keterangan wajib diisi", ToastType.WARNING)
                    )
                    else -> {
                        _uiState.update {
                            it.copy(
                                selectedStatus = draftStatus,
                                memo = draftMemo,
                                showStatusPicker = false
                            )
                        }
                        updateButtonStates()
                        performClockIn()
                    }
                }
            }
            is AttendanceEvent.OnStatusPickerDismissed -> {
                _uiState.update {
                    it.copy(
                        showStatusPicker = false,
                        draftStatus = it.selectedStatus,
                        draftMemo = it.memo
                    )
                }
                updateButtonStates()
            }
            is AttendanceEvent.Refresh -> performRefresh()
        }
    }

    private fun performRefresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val settingsJob = launch { loadSettings() }
            val locationJob = launch { fetchLocation() }
            settingsJob.join()
            locationJob.join()
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    private fun loadSettings() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val result = attendanceRepository.getAttendanceSettings(_uiState.value.userType)) {
                is Resource.Success -> {
                    val settings = result.data
                    _uiState.update {
                        it.copy(
                            settings = settings,
                            isLoading = false,
                            hasLoadedSettings = true
                        )
                    }
                    // Load initial status & validate windows
                    loadTodayStatus()
                    validateAttendanceWindows()
                    val state = _uiState.value
                    if (state.latitude != null && state.longitude != null) {
                        updateZoneStatus(state.latitude, state.longitude)
                    }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isLoading = false, hasLoadedSettings = true) }
                    _effect.trySend(
                        AttendanceEffect.ShowToast(
                            result.message ?: "Gagal memuat pengaturan presensi",
                            ToastType.ERROR
                        )
                    )
                }
                else -> _uiState.update { it.copy(isLoading = false) }
            }
            updateInitialLoadingState()
        }
    }

    private fun validateAttendanceWindows() {
        val settings = _uiState.value.settings ?: return
        val validation = TimeWindowValidator.validateTimeWindows(settings)
        val state = _uiState.value
        val enteredClockInWindow = !previousClockInWindow && validation.isWithinCheckInWindow
        val countdownText = buildCountdownText(state, validation)

        _uiState.update {
            it.copy(
                isWithinClockInWindow = validation.isWithinCheckInWindow,
                isWithinClockOutWindow = validation.isWithinCheckOutWindow,
                hasEnteredClockOutPeriod = validation.hasEnteredCheckOutPeriod,
                activeCountdownText = countdownText
            )
        }

        previousClockInWindow = validation.isWithinCheckInWindow
        previousClockOutWindow = validation.isWithinCheckOutWindow

        updateButtonStates()
    }

    private fun updateZoneStatus(latitude: Double, longitude: Double) {
        val settings = _uiState.value.settings ?: return

        val userLocation = LocationData(
            latitude = latitude,
            longitude = longitude,
            accuracy = _uiState.value.accuracy ?: 50f,
            timestamp = System.currentTimeMillis()
        )

        val schoolZone = ZoneDetector.SchoolZone(
            centerLat = settings.geofence.lat,
            centerLng = settings.geofence.lng,
            radiusMeters = settings.geofence.radius,
            type = settings.geofence.type,
            polygonPoints = settings.geofence.points
        )

        val isInsideZone = ZoneDetector.isUserInsideZone(userLocation, schoolZone)

        val currentState = _uiState.value
        val requiresOutsideZoneStatus = !currentState.hasClockedIn && currentState.isWithinClockInWindow

        _uiState.update {
            val nextSelectedStatus = if (isInsideZone) null else it.selectedStatus
            it.copy(
                isUserInsideZone = isInsideZone,
                selectedStatus = nextSelectedStatus,
                draftStatus = if (isInsideZone) null else it.draftStatus,
                showStatusPicker = false
            )
        }

        updateButtonStates()
    }

    private fun updateButtonStates() {
        val state = _uiState.value
        val hasValidLocation = state.locationState == LocationFetchState.Success && !state.isMockLocationDetected

        val isClockInEnabled = hasValidLocation && state.isWithinClockInWindow && !state.hasClockedIn

        val isClockOutEnabled = hasValidLocation && state.isWithinClockOutWindow &&
                !state.hasClockedOut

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
                val timezone = _uiState.value.settings?.timezone ?: DEFAULT_TIMEZONE
                val now = ZonedDateTime.now(safeZoneId(timezone))
                _uiState.update {
                    it.copy(
                        currentDate = now.format(dateFormatter),
                        currentTime = now.format(timeFormatter)
                    )
                }
                // Validate time windows every second (real-time check)
                validateAttendanceWindows()
                delay(1000)
            }
        }
    }

    private fun loadTodayStatus() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val resource = attendanceRepository.getTodayAttendance()) {
                is Resource.Success -> {
                    val todayRecord = resource.data
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            hasLoadedTodayStatus = true,
                            attendanceStatus = todayRecord?.status,
                            hasClockedIn = todayRecord?.checkInAt != null,
                            hasClockedOut = todayRecord?.checkOutAt != null,
                            clockInTime = todayRecord?.checkInAt?.extractTime(),
                            clockOutTime = todayRecord?.checkOutAt?.extractTime(),
                            checkInMemo = todayRecord?.checkInMemo,
                            checkOutMemo = todayRecord?.checkOutMemo
                        )
                    }
                    updateButtonStates()
                    updateInitialLoadingState()
                    val state = _uiState.value
                    if (state.latitude != null && state.longitude != null) {
                        updateZoneStatus(state.latitude, state.longitude)
                    }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isLoading = false, hasLoadedTodayStatus = true) }
                    _effect.trySend(
                        AttendanceEffect.ShowToast(
                            resource.message ?: "Gagal memuat data presensi",
                            ToastType.ERROR
                        )
                    )
                    updateInitialLoadingState()
                }
                is Resource.Loading, is Resource.Idle -> {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    private fun fetchLocation() {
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
                        AttendanceEffect.ShowToast(
                            result.message ?: "Gagal mengambil lokasi",
                            ToastType.ERROR
                        )
                    )
                }
                else -> {}
            }
        }
    }

    private fun performClockIn() {
        viewModelScope.launch {
            val state = _uiState.value

            // Validate button is enabled
            if (!state.isClockInEnabled) {
                _effect.trySend(
                    AttendanceEffect.ShowToast(
                        clockInDisabledMessage(state),
                        ToastType.ERROR
                    )
                )
                return@launch
            }

            if (state.isMockLocationDetected) {
                handleMockLocationBlocked(state.locationErrorMessage)
                return@launch
            }

            // Outside zone with no status selected → open modal instead of proceeding
            if (!state.isUserInsideZone && state.selectedStatus == null) {
                _uiState.update { it.copy(showStatusPicker = true, draftStatus = null, draftMemo = "") }
                return@launch
            }

            _uiState.update { it.copy(isSubmitting = true) }

            // Re-fetch fresh location for clock-in
            var freshLocation: LocationData? = null
            _uiState.update { it.copy(locationState = LocationFetchState.Fetching) }
            when (val locResult = locationService.getCurrentLocation()) {
                is Resource.Success -> {
                    val loc = locResult.data ?: return@launch
                    freshLocation = loc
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
                    handleLocationErrorBeforeSubmit(locResult)
                    _effect.trySend(
                        AttendanceEffect.ShowToast(
                            locResult.message ?: "Gagal mengambil lokasi untuk clock in",
                            ToastType.ERROR
                        )
                    )
                    return@launch
                }
                else -> {}
            }

            val location = freshLocation ?: run {
                _uiState.update { it.copy(isSubmitting = false) }
                _effect.trySend(
                    AttendanceEffect.ShowToast("Koordinat lokasi tidak tersedia", ToastType.ERROR)
                )
                return@launch
            }

            val request = ClockRequest(
                method = AttendanceMethod.GPS.name,
                lat = location.latitude,
                lng = location.longitude,
                memo = state.memo.ifBlank { null },
                photoUrl = state.uploadedPhotoUrl,
                status = if (state.isUserInsideZone) null else state.selectedStatus
            )

            // Use new enhanced ClockInUseCase with zone & time validation
            val settings = state.settings
            val userLocation = LocationData(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracy = location.accuracy,
                timestamp = System.currentTimeMillis()
            )

            if (settings != null) {
                clockInUseCase(request, userLocation, settings, state.userType ?: "student").collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {}
                        is Resource.Success -> {
                            val attendance = resource.data
                            val clockInTime = attendance?.checkInAt?.extractTime()
                                ?: SimpleDateFormat("HH:mm", Locale("id", "ID")).format(Date())
                            val wasOutsideZoneSubmission = state.selectedStatus != null

                            // Check if late
                            val lateInfo = if (settings.schedule.isNotEmpty() && attendance?.checkInAt != null) {
                                val todaySchedule = findTodaySchedule(settings.schedule)
                                val checkInDeadline = todaySchedule?.schoolStart ?: todaySchedule?.checkInEnd
                                if (checkInDeadline != null) {
                                    LateTolerance.calculateLateInfo(
                                        clockInTime,
                                        checkInDeadline,
                                        settings.lateToleranceMinutes
                                    )
                                } else null
                            } else null

                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    hasClockedIn = true,
                                    hasClockedOut = it.hasClockedOut || wasOutsideZoneSubmission,
                                    clockInTime = clockInTime,
                                    attendanceStatus = attendance?.status,
                                    lateMinutes = lateInfo?.lateMinutes ?: 0,
                                    lateMessage = lateInfo?.lateMessage ?: "",
                                    checkInMemo = attendance?.checkInMemo ?: state.memo.ifBlank { null },
                                    capturedPhotoUri = null,
                                    uploadedPhotoUrl = null,
                                    memo = "",
                                    selectedStatus = null,
                                    draftStatus = null,
                                    draftMemo = ""
                                )
                            }

                            val message = if (lateInfo?.isLate == true) {
                                "Berhasil clock in pada $clockInTime. ${lateInfo.lateMessage}"
                            } else {
                                "Berhasil clock in pada $clockInTime"
                            }

                            _effect.trySend(
                                AttendanceEffect.ShowToast(message, ToastType.SUCCESS)
                            )

                            if (lateInfo?.exceedsTolerance == true) {
                                _effect.trySend(
                                    AttendanceEffect.ShowLateWarningDialog(lateInfo.lateMinutes)
                                )
                            }

                            loadTodayStatus()
                            updateButtonStates()
                        }
                        is Resource.Error -> {
                            _uiState.update { it.copy(isSubmitting = false) }
                            _effect.trySend(
                                AttendanceEffect.ShowToast(
                                    resource.message ?: "Gagal melakukan clock in",
                                    ToastType.ERROR
                                )
                            )
                        }
                        is Resource.Idle -> {}
                    }
                }
            } else {
                _uiState.update { it.copy(isSubmitting = false) }
                _effect.trySend(
                    AttendanceEffect.ShowToast("Pengaturan presensi belum dimuat", ToastType.ERROR)
                )
            }
        }
    }

    private fun performClockOut() {
        viewModelScope.launch {
            val state = _uiState.value
            
            // Validate button is enabled
            if (!state.isClockOutEnabled) {
                _effect.trySend(
                    AttendanceEffect.ShowToast(
                        clockOutDisabledMessage(state),
                        ToastType.ERROR
                    )
                )
                return@launch
            }

            if (state.isMockLocationDetected) {
                handleMockLocationBlocked(state.locationErrorMessage)
                return@launch
            }

            _uiState.update { it.copy(isSubmitting = true) }

            // Re-fetch location for clock-out
            _uiState.update { it.copy(locationState = LocationFetchState.Fetching) }
            when (val locResult = locationService.getCurrentLocation()) {
                is Resource.Success -> {
                    val location = locResult.data ?: return@launch
                    _uiState.update {
                        it.copy(
                            locationState = LocationFetchState.Success,
                            latitude = location.latitude,
                            longitude = location.longitude,
                            accuracy = location.accuracy,
                            isMockLocationDetected = false,
                            showMockLocationDialog = false,
                            locationErrorMessage = null
                        )
                    }
                    updateZoneStatus(location.latitude, location.longitude)
                }
                is Resource.Error -> {
                    handleLocationErrorBeforeSubmit(locResult)
                    _effect.trySend(
                        AttendanceEffect.ShowToast(
                            locResult.message ?: "Gagal mengambil lokasi untuk clock out",
                            ToastType.ERROR
                        )
                    )
                    return@launch
                }
                else -> {}
            }

            val currentState = _uiState.value
            if (currentState.latitude == null || currentState.longitude == null) {
                _uiState.update { it.copy(isSubmitting = false) }
                _effect.trySend(
                    AttendanceEffect.ShowToast("Koordinat lokasi tidak tersedia", ToastType.ERROR)
                )
                return@launch
            }

            val request = ClockRequest(
                method = AttendanceMethod.GPS.name,
                lat = currentState.latitude,
                lng = currentState.longitude,
                memo = currentState.memo.ifBlank { null },
                photoUrl = currentState.uploadedPhotoUrl,
                status = if (currentState.isUserInsideZone) null else currentState.selectedStatus
            )

            // Use new enhanced ClockOutUseCase with zone validation
            val settings = currentState.settings
            val userLocation = LocationData(
                latitude = currentState.latitude ?: 0.0,
                longitude = currentState.longitude ?: 0.0,
                accuracy = currentState.accuracy ?: 50f,
                timestamp = System.currentTimeMillis()
            )

            if (settings != null) {
                clockOutUseCase(request, userLocation, settings).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {}
                        is Resource.Success -> {
                            val attendance = resource.data
                            val clockOutTime = attendance?.checkOutAt?.extractTime()
                                ?: SimpleDateFormat("HH:mm", Locale("id", "ID")).format(Date())
                            val lateInfo = if (settings.schedule.isNotEmpty() && attendance?.checkOutAt != null) {
                                val todaySchedule = findTodaySchedule(settings.schedule)
                                val checkOutDeadline = todaySchedule?.schoolEnd ?: todaySchedule?.checkOutEnd ?: settings.checkOutEnd
                                if (checkOutDeadline != null) {
                                    LateTolerance.calculateLateInfo(
                                        clockOutTime,
                                        checkOutDeadline,
                                        settings.lateToleranceMinutes
                                    )
                                } else null
                            } else null
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    hasClockedOut = true,
                                    clockOutTime = clockOutTime,
                                    attendanceStatus = attendance?.status,
                                    lateMinutes = lateInfo?.lateMinutes ?: 0,
                                    lateMessage = lateInfo?.lateMessage ?: "",
                                    checkOutMemo = attendance?.checkOutMemo ?: currentState.memo.ifBlank { null },
                                    capturedPhotoUri = null,
                                    uploadedPhotoUrl = null,
                                    memo = "",
                                    selectedStatus = null,
                                    draftStatus = null,
                                    draftMemo = ""
                                )
                            }
                            _effect.trySend(
                                AttendanceEffect.ShowToast(
                                    if (lateInfo?.isLate == true) {
                                        "Berhasil clock out pada $clockOutTime. ${lateInfo.lateMessage}"
                                    } else {
                                        "Berhasil clock out pada $clockOutTime"
                                    },
                                    ToastType.SUCCESS
                                )
                            )
                            if (lateInfo?.exceedsTolerance == true) {
                                _effect.trySend(
                                    AttendanceEffect.ShowLateWarningDialog(lateInfo.lateMinutes)
                                )
                            }
                            loadTodayStatus()
                            updateButtonStates()
                        }
                        is Resource.Error -> {
                            _uiState.update { it.copy(isSubmitting = false) }
                            _effect.trySend(
                                AttendanceEffect.ShowToast(
                                    resource.message ?: "Gagal melakukan clock out",
                                    ToastType.ERROR
                                )
                            )
                        }
                        is Resource.Idle -> {}
                    }
                }
            } else {
                _uiState.update { it.copy(isSubmitting = false) }
                _effect.trySend(
                    AttendanceEffect.ShowToast("Pengaturan presensi belum dimuat", ToastType.ERROR)
                )
            }
        }
    }

    /** Parses an ISO 8601 UTC timestamp and formats it as local time (HH:mm). */
    private fun String.extractTime(): String? {
        return try {
            val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
            inputFormat.timeZone = java.util.TimeZone.getTimeZone("UTC")

            val outputFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
            outputFormat.timeZone = java.util.TimeZone.getDefault()

            val date = inputFormat.parse(this)
            date?.let { outputFormat.format(it) }
        } catch (e: Exception) {
            try {
                val fallbackFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault())
                fallbackFormat.timeZone = java.util.TimeZone.getTimeZone("UTC")

                val outputFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
                outputFormat.timeZone = java.util.TimeZone.getDefault()

                val date = fallbackFormat.parse(this)
                date?.let { outputFormat.format(it) }
            } catch (e2: Exception) {
                null
            }
        }
    }

    private fun getTodayDayOfWeek(): Int {
        val timezone = _uiState.value.settings?.timezone ?: DEFAULT_TIMEZONE
        val zoneId = safeZoneId(timezone)
        return ZonedDateTime.now(zoneId).dayOfWeek.value
    }

    private fun getTodayDateString(): String {
        val timezone = _uiState.value.settings?.timezone ?: DEFAULT_TIMEZONE
        return ZonedDateTime.now(safeZoneId(timezone)).toLocalDate().toString()
    }

    private fun clockInDisabledMessage(state: AttendanceUiState): String {
        return when {
            state.isMockLocationDetected -> LocationService.MOCK_LOCATION_ERROR_MESSAGE
            state.locationState != LocationFetchState.Success -> state.locationErrorMessage ?: "Lokasi belum tersedia"
            state.hasClockedIn -> "Anda sudah presensi masuk hari ini"
            !state.isWithinClockInWindow -> "Waktu presensi masuk sudah berakhir"
            !state.isUserInsideZone && state.selectedStatus == null -> "Anda di luar zona. Pilih status terlebih dahulu"
            else -> "Presensi masuk tidak dapat dilakukan saat ini"
        }
    }

    private fun clockOutDisabledMessage(state: AttendanceUiState): String {
        return when {
            state.isMockLocationDetected -> LocationService.MOCK_LOCATION_ERROR_MESSAGE
            state.locationState != LocationFetchState.Success -> state.locationErrorMessage ?: "Lokasi belum tersedia"
            state.hasClockedOut -> "Anda sudah presensi keluar hari ini"
            !state.isWithinClockOutWindow -> "Belum masuk rentang waktu presensi keluar"
            else -> "Presensi keluar tidak dapat dilakukan saat ini"
        }
    }

    private fun safeZoneId(timezone: String): ZoneId {
        return runCatching { ZoneId.of(timezone) }
            .getOrElse { ZoneId.of(DEFAULT_TIMEZONE) }
    }

    private fun updateInitialLoadingState() {
        val state = _uiState.value
        val isReady = state.hasLoadedSettings && state.hasLoadedTodayStatus && state.hasLoadedLocation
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
            AttendanceEffect.ShowToast(
                message ?: LocationService.MOCK_LOCATION_ERROR_MESSAGE,
                ToastType.ERROR
            )
        )
    }

    private fun findTodaySchedule(schedule: List<DaySchedule>): DaySchedule? {
        val isoDay = getTodayDayOfWeek()
        schedule.find { it.day == isoDay }?.let { return it }

        val fallbackDays = listOf(
            isoDay - 1,
            (isoDay % 7) + 1,
            isoDay % 7
        )

        return fallbackDays
            .filter { it >= 0 }
            .firstNotNullOfOrNull { candidate -> schedule.find { it.day == candidate } }
    }

    private fun buildCountdownText(
        state: AttendanceUiState,
        validation: TimeWindowValidator.WindowValidationResult
    ): String? {
        if (state.hasClockedOut) return null

        val isClockOutMode = state.hasClockedIn || (!state.hasClockedOut && validation.hasEnteredCheckOutPeriod)
        val checkInCountdown = validation.checkInWindow?.endTime?.let { formatRemainingTime(validation.currentTime.toSecondOfDay(), it.toSecondOfDay()) }
        val checkOutCountdown = validation.checkOutWindow?.endTime?.let { formatRemainingTime(validation.currentTime.toSecondOfDay(), it.toSecondOfDay()) }

        return when {
            isClockOutMode && validation.isWithinCheckOutWindow && checkOutCountdown != null ->
                "Sisa waktu presensi keluar: $checkOutCountdown"

            !isClockOutMode && validation.isWithinCheckInWindow && checkInCountdown != null ->
                "Sisa waktu presensi masuk: $checkInCountdown"

            else -> null
        }
    }

    private fun formatRemainingTime(currentSeconds: Int, endSeconds: Int): String? {
        val remainingSeconds = Duration.ofSeconds((endSeconds - currentSeconds).toLong()).seconds
        if (remainingSeconds < 0) return null
        val minutes = remainingSeconds / 60
        val seconds = remainingSeconds % 60
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    private fun uploadPhoto(bytes: ByteArray, fileName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingPhoto = true) }

            val reqPresigned = CreatePresigned(
                fileName = fileName,
                fileSize = bytes.size.toLong(),
                type = "ATTENDANCE",
                fileType = "image/jpeg",
                acl = "public-read"
            )

            createPresignedUrlUseCase(reqPresigned).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {}
                    is Resource.Success -> {
                        val uploadUrl = resource.data?.uploadUrl
                        val fileUrl = resource.data?.fileUrl
                        if (uploadUrl != null) {
                            val uploadSuccess = uploadFileToUrl(uploadUrl, bytes, "image/jpeg", "public-read")
                            if (uploadSuccess) {
                                _uiState.update {
                                    it.copy(
                                        isUploadingPhoto = false,
                                        uploadedPhotoUrl = fileUrl?.let { url -> Constant.getAssetUrl(url) }
                                    )
                                }
                                _effect.trySend(
                                    AttendanceEffect.ShowToast("Foto berhasil diupload", ToastType.SUCCESS)
                                )
                            } else {
                                _uiState.update { it.copy(isUploadingPhoto = false) }
                                _effect.trySend(
                                    AttendanceEffect.ShowToast("Gagal mengupload foto", ToastType.ERROR)
                                )
                            }
                        } else {
                            _uiState.update { it.copy(isUploadingPhoto = false) }
                            _effect.trySend(
                                AttendanceEffect.ShowToast("Gagal menyiapkan upload", ToastType.ERROR)
                            )
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isUploadingPhoto = false) }
                        _effect.trySend(
                            AttendanceEffect.ShowToast(
                                resource.message ?: "Gagal menyiapkan upload foto",
                                ToastType.ERROR
                            )
                        )
                    }
                    is Resource.Idle -> {}
                }
            }
        }
    }

    private suspend fun uploadFileToUrl(
        url: String,
        file: ByteArray,
        mimeType: String,
        acl: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val contentType = mimeType.ifEmpty { "application/octet-stream" }
            val requestBody = file.toRequestBody(contentType.toMediaTypeOrNull())

            val requestBuilder = Request.Builder()
                .url(url)
                .put(requestBody)
                .addHeader("Content-Type", contentType)

            if (!acl.isNullOrEmpty()) {
                requestBuilder.addHeader("x-amz-acl", acl)
            }

            val request = requestBuilder.build()
            val response = uploadOkHttpClient.newCall(request).execute()
            response.use { it.isSuccessful }
        } catch (e: Exception) {
            false
        }
    }
}

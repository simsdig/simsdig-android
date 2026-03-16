package com.android.coreapp.ui.screen.attendance

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.coreapp.ui.components.ToastType
import com.android.coreapp.utils.LocationService
import com.android.data.utils.Constant
import com.android.domain.common.Resource
import com.android.domain.model.attendance.AttendanceMethod
import com.android.domain.model.attendance.ClockRequest
import com.android.domain.model.letter.CreatePresigned
import com.android.domain.usecase.attendance.ClockInUseCase
import com.android.domain.usecase.attendance.ClockOutUseCase
import com.android.domain.usecase.attendance.GetAttendanceRecordsUseCase
import com.android.domain.usecase.letter.CreatePresignedUrlUseCase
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AttendanceViewModel(
    private val locationService: LocationService,
    private val clockInUseCase: ClockInUseCase,
    private val clockOutUseCase: ClockOutUseCase,
    private val getAttendanceRecordsUseCase: GetAttendanceRecordsUseCase,
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val uploadOkHttpClient: OkHttpClient
) : ViewModel() {

    companion object {
        private const val HISTORY_PAGE_SIZE = 10
    }

    private val _uiState = MutableStateFlow(AttendanceUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AttendanceEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        startClock()
    }

    fun onEvent(event: AttendanceEvent) {
        when (event) {
            is AttendanceEvent.LoadAttendanceStatus -> loadTodayStatus()
            is AttendanceEvent.FetchLocation -> fetchLocation()
            is AttendanceEvent.RetryLocation -> fetchLocation()
            is AttendanceEvent.ClockIn -> performClockIn()
            is AttendanceEvent.ClockOut -> performClockOut()
            is AttendanceEvent.OnMemoChanged -> _uiState.update { it.copy(memo = event.memo) }
            is AttendanceEvent.OnPhotoCaptured -> _uiState.update { it.copy(capturedPhotoUri = event.uri) }
            is AttendanceEvent.OnPhotoReadyForUpload -> uploadPhoto(event.bytes, event.fileName)
            is AttendanceEvent.OnRemovePhoto -> _uiState.update {
                it.copy(capturedPhotoUri = null, uploadedPhotoUrl = null)
            }
            is AttendanceEvent.OnCameraUnavailable -> _uiState.update { it.copy(isCameraAvailable = false) }
            is AttendanceEvent.LoadMoreHistory -> loadMoreHistory()
            is AttendanceEvent.RefreshHistory -> refreshHistory()
            is AttendanceEvent.OnMonthYearChanged -> {
                _uiState.update {
                    it.copy(
                        selectedMonth = event.month,
                        selectedYear = event.year,
                        historyPage = 1,
                        attendanceRecords = emptyList(),
                        isEndReached = false,
                        historyError = null
                    )
                }
                loadHistory(page = 1)
            }
        }
    }

    private fun startClock() {
        viewModelScope.launch {
            val dateFormat = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID"))
            val timeFormat = SimpleDateFormat("HH:mm:ss", Locale("id", "ID"))

            while (isActive) {
                val now = Date()
                _uiState.update {
                    it.copy(
                        currentDate = dateFormat.format(now),
                        currentTime = timeFormat.format(now)
                    )
                }
                delay(1000)
            }
        }
    }

    private fun loadTodayStatus() {
        viewModelScope.launch {
            getAttendanceRecordsUseCase(page = 1, limit = 10).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoadingRecords = true) }
                    is Resource.Success -> {
                        val records = resource.data ?: emptyList()
                        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                        val todayRecord = records.find { it.date?.startsWith(todayStr) == true }
                        _uiState.update {
                            it.copy(
                                isLoadingRecords = false,
                                attendanceRecords = records,
                                attendanceStatus = todayRecord?.status,
                                hasClockedIn = todayRecord?.checkInAt != null,
                                hasClockedOut = todayRecord?.checkOutAt != null,
                                clockInTime = todayRecord?.checkInAt?.extractTime(),
                                clockOutTime = todayRecord?.checkOutAt?.extractTime(),
                                isEndReached = records.size < HISTORY_PAGE_SIZE,
                                historyPage = 1,
                                historyError = null
                            )
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoadingRecords = false,
                                historyError = resource.message
                            )
                        }
                        _effect.send(
                            AttendanceEffect.ShowToast(
                                resource.message ?: "Gagal memuat data absensi",
                                ToastType.ERROR
                            )
                        )
                    }
                    is Resource.Idle -> {}
                }
            }
        }
    }

    private fun loadHistory(page: Int) {
        val state = _uiState.value
        viewModelScope.launch {
            getAttendanceRecordsUseCase(
                page = page,
                limit = HISTORY_PAGE_SIZE,
                month = state.selectedMonth,
                year = state.selectedYear
            ).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update {
                            if (page == 1) it.copy(isLoadingRecords = true)
                            else it.copy(isLoadingMore = true)
                        }
                    }
                    is Resource.Success -> {
                        val newRecords = resource.data ?: emptyList()
                        _uiState.update {
                            it.copy(
                                isLoadingRecords = false,
                                isLoadingMore = false,
                                attendanceRecords = if (page == 1) newRecords
                                    else it.attendanceRecords + newRecords,
                                isEndReached = newRecords.size < HISTORY_PAGE_SIZE,
                                historyPage = page,
                                historyError = null
                            )
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoadingRecords = false,
                                isLoadingMore = false,
                                historyError = resource.message
                            )
                        }
                    }
                    is Resource.Idle -> {}
                }
            }
        }
    }

    private fun loadMoreHistory() {
        val state = _uiState.value
        if (state.isLoadingMore || state.isLoadingRecords || state.isEndReached) return
        loadHistory(page = state.historyPage + 1)
    }

    private fun refreshHistory() {
        _uiState.update {
            it.copy(
                attendanceRecords = emptyList(),
                historyPage = 1,
                isEndReached = false,
                historyError = null
            )
        }
        loadHistory(page = 1)
    }

    private fun fetchLocation() {
        viewModelScope.launch {
            _uiState.update { it.copy(locationState = LocationFetchState.Fetching) }

            when (val result = locationService.getCurrentLocation()) {
                is Resource.Success -> {
                    val location = result.data!!
                    _uiState.update {
                        it.copy(
                            locationState = LocationFetchState.Success,
                            latitude = location.latitude,
                            longitude = location.longitude,
                            accuracy = location.accuracy
                        )
                    }
                }
                is Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            locationState = LocationFetchState.Error,
                            latitude = result.data?.latitude,
                            longitude = result.data?.longitude,
                            accuracy = result.data?.accuracy
                        )
                    }
                    _effect.send(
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
            _uiState.update { it.copy(isSubmitting = true) }

            // Re-fetch fresh location for clock-in
            _uiState.update { it.copy(locationState = LocationFetchState.Fetching) }
            when (val locResult = locationService.getCurrentLocation()) {
                is Resource.Success -> {
                    val location = locResult.data!!
                    _uiState.update {
                        it.copy(
                            locationState = LocationFetchState.Success,
                            latitude = location.latitude,
                            longitude = location.longitude,
                            accuracy = location.accuracy
                        )
                    }
                }
                is Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            locationState = LocationFetchState.Error
                        )
                    }
                    _effect.send(
                        AttendanceEffect.ShowToast(
                            locResult.message ?: "Gagal mengambil lokasi untuk clock in",
                            ToastType.ERROR
                        )
                    )
                    return@launch
                }
                else -> {}
            }

            val state = _uiState.value
            val request = ClockRequest(
                method = AttendanceMethod.GPS.name,
                lat = state.latitude,
                lng = state.longitude,
                memo = state.memo.ifBlank { null },
                photoUrl = state.uploadedPhotoUrl
            )

            clockInUseCase(request).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {}
                    is Resource.Success -> {
                        val attendance = resource.data
                        val clockInTime = attendance?.checkInAt?.extractTime()
                            ?: SimpleDateFormat("HH:mm", Locale("id", "ID")).format(Date())
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                hasClockedIn = true,
                                clockInTime = clockInTime,
                                attendanceStatus = attendance?.status,
                                capturedPhotoUri = null,
                                uploadedPhotoUrl = null,
                                memo = ""
                            )
                        }
                        _effect.send(
                            AttendanceEffect.ShowToast(
                                "Berhasil clock in pada $clockInTime",
                                ToastType.SUCCESS
                            )
                        )
                        loadTodayStatus()
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        _effect.send(
                            AttendanceEffect.ShowToast(
                                resource.message ?: "Gagal melakukan clock in",
                                ToastType.ERROR
                            )
                        )
                    }
                    is Resource.Idle -> {}
                }
            }
        }
    }

    private fun performClockOut() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }

            // Re-fetch location for clock-out
            _uiState.update { it.copy(locationState = LocationFetchState.Fetching) }
            when (val locResult = locationService.getCurrentLocation()) {
                is Resource.Success -> {
                    val location = locResult.data!!
                    _uiState.update {
                        it.copy(
                            locationState = LocationFetchState.Success,
                            latitude = location.latitude,
                            longitude = location.longitude,
                            accuracy = location.accuracy
                        )
                    }
                }
                is Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            locationState = LocationFetchState.Error
                        )
                    }
                    _effect.send(
                        AttendanceEffect.ShowToast(
                            locResult.message ?: "Gagal mengambil lokasi untuk clock out",
                            ToastType.ERROR
                        )
                    )
                    return@launch
                }
                else -> {}
            }

            val state = _uiState.value
            val request = ClockRequest(
                method = AttendanceMethod.GPS.name,
                lat = state.latitude,
                lng = state.longitude,
                memo = state.memo.ifBlank { null },
                photoUrl = state.uploadedPhotoUrl
            )

            clockOutUseCase(request).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {}
                    is Resource.Success -> {
                        val attendance = resource.data
                        val clockOutTime = attendance?.checkOutAt?.extractTime()
                            ?: SimpleDateFormat("HH:mm", Locale("id", "ID")).format(Date())
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                hasClockedOut = true,
                                clockOutTime = clockOutTime,
                                attendanceStatus = attendance?.status,
                                capturedPhotoUri = null,
                                uploadedPhotoUrl = null,
                                memo = ""
                            )
                        }
                        _effect.send(
                            AttendanceEffect.ShowToast(
                                "Berhasil clock out pada $clockOutTime",
                                ToastType.SUCCESS
                            )
                        )
                        loadTodayStatus()
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        _effect.send(
                            AttendanceEffect.ShowToast(
                                resource.message ?: "Gagal melakukan clock out",
                                ToastType.ERROR
                            )
                        )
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
                                _effect.send(
                                    AttendanceEffect.ShowToast("Foto berhasil diupload", ToastType.SUCCESS)
                                )
                            } else {
                                _uiState.update { it.copy(isUploadingPhoto = false) }
                                _effect.send(
                                    AttendanceEffect.ShowToast("Gagal mengupload foto", ToastType.ERROR)
                                )
                            }
                        } else {
                            _uiState.update { it.copy(isUploadingPhoto = false) }
                            _effect.send(
                                AttendanceEffect.ShowToast("Gagal menyiapkan upload", ToastType.ERROR)
                            )
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isUploadingPhoto = false) }
                        _effect.send(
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

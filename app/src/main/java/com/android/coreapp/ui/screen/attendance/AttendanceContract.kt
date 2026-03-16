package com.android.coreapp.ui.screen.attendance

import android.net.Uri
import com.android.coreapp.ui.components.ToastType
import com.android.domain.model.attendance.Attendance
import com.android.domain.model.attendance.AttendanceStatus

data class AttendanceUiState(
    val isLoading: Boolean = false,
    val currentTime: String = "",
    val currentDate: String = "",

    // Attendance Status
    val hasClockedIn: Boolean = false,
    val hasClockedOut: Boolean = false,
    val clockInTime: String? = null,
    val clockOutTime: String? = null,
    val attendanceStatus: AttendanceStatus? = null,

    // Location
    val locationState: LocationFetchState = LocationFetchState.Idle,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracy: Float? = null,

    // Photo & Memo
    val capturedPhotoUri: Uri? = null,
    val memo: String = "",
    val isCameraAvailable: Boolean = true,
    val isUploadingPhoto: Boolean = false,
    val uploadedPhotoUrl: String? = null,

    // Submission
    val isSubmitting: Boolean = false,

    // Attendance History
    val attendanceRecords: List<Attendance> = emptyList(),
    val isLoadingRecords: Boolean = false,

    // History Pagination & Filter
    val historyPage: Int = 1,
    val isLoadingMore: Boolean = false,
    val isEndReached: Boolean = false,
    val selectedMonth: Int = java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1,
    val selectedYear: Int = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR),
    val historyError: String? = null
)

enum class LocationFetchState {
    Idle, Fetching, Success, Error
}

sealed interface AttendanceEvent {
    data object LoadAttendanceStatus : AttendanceEvent
    data object FetchLocation : AttendanceEvent
    data object RetryLocation : AttendanceEvent
    data object ClockIn : AttendanceEvent
    data object ClockOut : AttendanceEvent
    data class OnMemoChanged(val memo: String) : AttendanceEvent
    data class OnPhotoCaptured(val uri: Uri?) : AttendanceEvent
    data class OnPhotoReadyForUpload(val bytes: ByteArray, val fileName: String) : AttendanceEvent
    data object OnRemovePhoto : AttendanceEvent
    data object OnCameraUnavailable : AttendanceEvent

    // History
    data object LoadMoreHistory : AttendanceEvent
    data object RefreshHistory : AttendanceEvent
    data class OnMonthYearChanged(val month: Int, val year: Int) : AttendanceEvent
}

sealed interface AttendanceEffect {
    data object NavigateBack : AttendanceEffect
    data class ShowToast(
        val message: String,
        val type: ToastType = ToastType.INFO
    ) : AttendanceEffect
}

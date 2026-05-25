package com.android.coreapp.ui.screen.attendance

import android.net.Uri
import com.android.coreapp.ui.components.ToastType
import com.android.domain.model.attendance.AttendanceSettings
import com.android.domain.model.attendance.AttendanceStatus

data class AttendanceUiState(
    val isInitialLoading: Boolean = true,
    val hasLoadedSettings: Boolean = false,
    val hasLoadedTodayStatus: Boolean = false,
    val hasLoadedLocation: Boolean = false,
    val isLoading: Boolean = false,
    val currentTime: String = "",
    val currentDate: String = "",

    // Attendance Status
    val hasClockedIn: Boolean = false,
    val hasClockedOut: Boolean = false,
    val clockInTime: String? = null,
    val clockOutTime: String? = null,
    val checkInMemo: String? = null,
    val checkOutMemo: String? = null,
    val attendanceStatus: AttendanceStatus? = null,

    // Location
    val locationState: LocationFetchState = LocationFetchState.Idle,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracy: Float? = null,
    val isMockLocationDetected: Boolean = false,
    val showMockLocationDialog: Boolean = false,
    val locationErrorMessage: String? = null,

    // Zone & Time Window
    val settings: AttendanceSettings? = null,
    val isUserInsideZone: Boolean = false,
    val isWithinClockInWindow: Boolean = false,
    val isWithinClockOutWindow: Boolean = false,
    val hasEnteredClockOutPeriod: Boolean = false,
    val activeCountdownText: String? = null,
    val lateMinutes: Int = 0,
    val lateMessage: String = "",
    val userType: String? = null,

    // Status Selection (for outside zone)
    val showStatusPicker: Boolean = false,
    val selectedStatus: AttendanceStatus? = null,
    val draftStatus: AttendanceStatus? = null,
    val draftMemo: String = "",

    // Button States
    val isClockInEnabled: Boolean = false,
    val isClockOutEnabled: Boolean = false,

    // Photo & Memo
    val capturedPhotoUri: Uri? = null,
    val memo: String = "",
    val isCameraAvailable: Boolean = true,
    val isUploadingPhoto: Boolean = false,
    val uploadedPhotoUrl: String? = null,

    // Submission
    val isSubmitting: Boolean = false,
    val isRefreshing: Boolean = false
)

enum class LocationFetchState {
    Idle, Fetching, Success, Error
}

sealed interface AttendanceEvent {
    data object LoadAttendanceStatus : AttendanceEvent
    data object LoadSettings : AttendanceEvent
    data object FetchLocation : AttendanceEvent
    data object RetryLocation : AttendanceEvent
    data object ClockIn : AttendanceEvent
    data object ClockOut : AttendanceEvent
    data class OnMemoChanged(val memo: String) : AttendanceEvent
    data class OnPhotoCaptured(val uri: Uri?) : AttendanceEvent
    data class OnPhotoReadyForUpload(val bytes: ByteArray, val fileName: String) : AttendanceEvent
    data object OnRemovePhoto : AttendanceEvent
    data object OnCameraUnavailable : AttendanceEvent
    data object OnLocationPermissionDenied : AttendanceEvent
    data object DismissMockLocationDialog : AttendanceEvent
    data class OnStatusSelected(val status: AttendanceStatus) : AttendanceEvent
    data class OnStatusPickerNoteChanged(val note: String) : AttendanceEvent
    data object OnStatusPickerConfirmed : AttendanceEvent
    data object OnStatusPickerDismissed : AttendanceEvent
    data object Refresh : AttendanceEvent
}

sealed interface AttendanceEffect {
    data object NavigateBack : AttendanceEffect
    data class ShowToast(
        val message: String,
        val type: ToastType = ToastType.INFO
    ) : AttendanceEffect
    data class ShowLateWarningDialog(val lateMinutes: Int) : AttendanceEffect
}

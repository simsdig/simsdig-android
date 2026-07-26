package com.android.feature.attendance.ui

import android.net.Uri
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.domain.model.AttendanceSettings
import com.android.feature.attendance.domain.model.AttendanceStatus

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

sealed interface AttendanceEffect {
    data object NavigateBack : AttendanceEffect
    data class ShowToast(
        val message: String,
        val type: ToastType = ToastType.INFO
    ) : AttendanceEffect
    data class ShowLateWarningDialog(val lateMinutes: Int) : AttendanceEffect
}

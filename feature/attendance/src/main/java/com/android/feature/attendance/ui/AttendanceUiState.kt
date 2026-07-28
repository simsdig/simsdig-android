package com.android.feature.attendance.ui

import android.net.Uri
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceReason
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.PhotoPolicy

data class AttendanceUiState(
    val isInitialLoading: Boolean = true,
    val hasLoadedConfig: Boolean = false,
    val hasLoadedLocation: Boolean = false,
    val isLoading: Boolean = false,
    val currentTime: String = "",
    val currentDate: String = "",

    // Bootstrap config — everything rendered below is driven by this, never hardcoded.
    val config: AttendanceConfig? = null,
    // Today only ever surfaces one DAILY slot; picking the first keeps this a single-button
    // screen while staying forward-compatible with a future PRAYER slot without a redesign.
    val activeSlot: AttendanceSlot? = null,

    // Derived from activeSlot.state/checkInAt/checkOutAt — kept as booleans/strings so the
    // existing ClockActionButton/PresenceCard widgets don't need to change shape.
    val hasClockedIn: Boolean = false,
    val hasClockedOut: Boolean = false,
    val clockInTime: String? = null,
    val clockOutTime: String? = null,
    val checkInMemo: String? = null,
    val checkOutMemo: String? = null,

    // Location
    val locationState: LocationFetchState = LocationFetchState.Idle,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracy: Float? = null,
    val isMockLocationDetected: Boolean = false,
    val showMockLocationDialog: Boolean = false,
    val locationErrorMessage: String? = null,

    // Zone + server-decided window state
    val isUserInsideZone: Boolean = false,
    val isWithinClockInWindow: Boolean = false,
    val isWithinClockOutWindow: Boolean = false,
    val hasEnteredClockOutPeriod: Boolean = false,
    val activeCountdownText: String? = null,
    val lateMinutes: Int = 0,
    val lateMessage: String = "",
    val userType: String? = null,

    // Reason selection (outside-zone bypass), rendered entirely from config.reasons
    val showReasonPicker: Boolean = false,
    val selectedReason: AttendanceReason? = null,
    val draftReason: AttendanceReason? = null,
    val draftNote: String = "",

    // Button states
    val isClockInEnabled: Boolean = false,
    val isClockOutEnabled: Boolean = false,

    // Photo & Memo
    val capturedPhotoUri: Uri? = null,
    val memo: String = "",
    val isCameraAvailable: Boolean = true,
    val isUploadingPhoto: Boolean = false,
    // The staged S3 key from POST /presigned (type=ATTENDANCE) — the punch request wants the
    // key itself, never a URL, unlike every other upload flow in this app.
    val uploadedPhotoKey: String? = null,
    // Durable (non-cache) copy of the captured photo, written as soon as it's captured — the
    // source of truth for the offline queue, since a presigned key stages for only ~24h.
    val localPhotoFilePath: String? = null,

    // Submission
    val isSubmitting: Boolean = false,
    val isRefreshing: Boolean = false
) {
    val isPhotoRequired: Boolean
        get() = activeSlot?.photoPolicy == PhotoPolicy.REQUIRED || selectedReason?.requiresEvidence == true
}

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

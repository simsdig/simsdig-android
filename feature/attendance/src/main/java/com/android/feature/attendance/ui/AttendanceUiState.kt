package com.android.feature.attendance.ui

import android.net.Uri
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.data.local.AttendanceFailedPunch
import com.android.feature.attendance.data.local.AttendancePunchEvidence
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.AttendanceSchedule
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.AttendanceWeek
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SubmittableStatus
import com.android.feature.attendance.domain.usecase.OfflineDay
import com.android.feature.attendance.domain.usecase.PeriodicPeriod
import com.android.feature.attendance.domain.usecase.PeriodicTapSchedule

data class AttendanceUiState(
    val isInitialLoading: Boolean = true,
    val hasLoadedConfig: Boolean = false,
    val hasLoadedLocation: Boolean = false,
    val isLoading: Boolean = false,
    val currentTime: String = "",
    val currentDate: String = "",
    val nowSecondOfDay: Int = -1,

    val config: AttendanceConfig? = null,
    val configError: String? = null,
    /** Set while the screen is drawn from the copy saved on the phone because the server was unreachable. */
    val savedDataTime: String? = null,
    val activeSlot: AttendanceSlot? = null,
    val week: AttendanceWeek? = null,

    val hasClockedIn: Boolean = false,
    val hasClockedOut: Boolean = false,
    val clockInTime: String? = null,
    val clockOutTime: String? = null,

    val checkInEvidence: AttendancePunchEvidence? = null,
    val checkOutEvidence: AttendancePunchEvidence? = null,
    val todayRecord: AttendanceRecord? = null,

    val failedPunches: List<AttendanceFailedPunch> = emptyList(),

    val queuedCheckIn: QueuedPunchUi? = null,
    val queuedCheckOut: QueuedPunchUi? = null,

    val leave: LeaveUi? = null,

    val isLocationPermissionMissing: Boolean = false,

    val locationState: LocationFetchState = LocationFetchState.Idle,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracy: Float? = null,
    val isMockLocationDetected: Boolean = false,
    val showMockLocationDialog: Boolean = false,
    val locationErrorMessage: String? = null,

    val isUserInsideZone: Boolean = false,
    val isWithinClockInWindow: Boolean = false,
    val isWithinClockOutWindow: Boolean = false,
    val hasEnteredClockOutPeriod: Boolean = false,
    val lateMinutes: Int = 0,
    val lateMessage: String = "",
    val userType: String? = null,
    val userName: String? = null,
    val role: AttendanceRole = AttendanceRole.OTHER,

    val periodicTapMinutes: List<Int> = emptyList(),
    val periodicTapDate: String? = null,
    val periodicMet: Int? = null,
    val periodicRequired: Int? = null,
    val isPeriodicSubmitting: Boolean = false,

    val isClockInEnabled: Boolean = false,
    val isClockOutEnabled: Boolean = false,

    val capturedPhotoUri: Uri? = null,
    val memo: String = "",
    val isCameraAvailable: Boolean = true,
    val isUploadingPhoto: Boolean = false,
    // The punch request wants the staged key itself, never a URL.
    val uploadedPhotoKey: String? = null,
    val localPhotoFilePath: String? = null,

    val isSubmitting: Boolean = false,
    val isRefreshing: Boolean = false
) {
    val holiday: AttendanceHoliday?
        get() = config?.holiday

    val isHolidayWithoutObligation: Boolean
        get() = holiday != null && activeSlot == null

    val hasNoObligationToday: Boolean
        get() = config != null && activeSlot == null

    val isConfigUnavailable: Boolean
        get() = configError != null

    /** Waits for the school's time zone, or the tap's day and time would read in the phone's own zone. */
    val refusedNotice: NoticeUi?
        get() {
            val failed = failedPunches.firstOrNull() ?: return null
            val timeZone = config?.timeZone ?: week?.timeZone ?: return null
            return AttendancePresenter.refusedNotice(failed, timeZone)
        }

    fun onConfigFailure(message: String): AttendanceUiState = copy(
        isLoading = false,
        hasLoadedConfig = true,
        configError = message.takeIf { config == null }
    )

    val isPhotoRequired: Boolean
        get() = activeSlot?.photoPolicy == PhotoPolicy.REQUIRED

    /** Not filtered client-side: the server already narrowed it to the reader's roles. */
    val submittableStatuses: List<SubmittableStatus>
        get() = config?.submittableStatuses.orEmpty()

    val canReportAbsence: Boolean
        get() = submittableStatuses.isNotEmpty()

    val todaySchedules: List<AttendanceSchedule>
        get() = activeSlot?.schedules.orEmpty()

    val isCheckOutMode: Boolean
        get() = hasClockedIn || (!hasClockedOut && hasEnteredClockOutPeriod)

    val isDepartureWithoutArrival: Boolean
        get() {
            val slot = activeSlot ?: return false
            if (config?.allowCheckOutWithoutCheckIn != true || !slot.requiresCheckOut || nowSecondOfDay < 0) return false
            val checkInCloses = OfflineDay.minutesOf(slot.window.checkInCloseAt) ?: return false
            return nowSecondOfDay / 60 > checkInCloses
        }

    val isDayComplete: Boolean
        get() = hasClockedOut || activeSlot?.state == SlotState.DONE

    val isBlockedByZone: Boolean
        get() = !isUserInsideZone && !isDayComplete &&
            (activeSlot?.state == SlotState.CHECK_IN || activeSlot?.state == SlotState.CHECK_OUT)

    val isPhotoSatisfied: Boolean
        get() = !isPhotoRequired || capturedPhotoUri != null

    val todayStatusLabel: String?
        get() = todayRecord?.outcome?.takeIf { it.isDeclared }?.label

    val todayNote: String?
        get() = todayRecord?.note?.takeIf { it.isNotBlank() }

    val hasPunchEvidence: Boolean
        get() = (hasClockedIn || hasClockedOut) &&
            (checkInEvidence != null || checkOutEvidence != null || todayNote != null || todayStatusLabel != null)

    val periodicSchedule: PeriodicTapSchedule?
        get() = PeriodicTapSchedule.from(activeSlot?.window)

    val currentPeriod: PeriodicPeriod?
        get() {
            if (nowSecondOfDay < 0 || activeSlot == null || hasClockedOut) return null
            if (todayRecord?.outcome?.isDeclared == true) return null
            return periodicSchedule?.periodAt(nowSecondOfDay / 60)
        }

    val isCurrentPeriodTapped: Boolean
        get() {
            val period = currentPeriod ?: return false
            return periodicTapMinutes.any(period::contains)
        }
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

    data class ShowRejected(val message: String) : AttendanceEffect
}

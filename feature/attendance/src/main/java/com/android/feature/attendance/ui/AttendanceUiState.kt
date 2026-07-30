package com.android.feature.attendance.ui

import android.net.Uri
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceReason
import com.android.feature.attendance.domain.model.AttendanceRecap
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotState

data class AttendanceUiState(
    val isInitialLoading: Boolean = true,
    val hasLoadedConfig: Boolean = false,
    val hasLoadedLocation: Boolean = false,
    val isLoading: Boolean = false,
    val currentTime: String = "",
    val currentDate: String = "",
    /**
     * Server-corrected "now" as a second-of-day. The day arc positions its fill, its marker and
     * its countdown against this — never the raw device wall clock, same trust rule the old
     * ticker followed.
     */
    val nowSecondOfDay: Int = -1,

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
    val lateMinutes: Int = 0,
    val lateMessage: String = "",
    val userType: String? = null,
    /** Greeting name from the cached session. Null until it loads, and the header just omits it. */
    val userName: String? = null,
    /**
     * Wording only — the API, the slot and the rules are identical for every role. See
     * [AttendanceRole] for why this never gates behaviour.
     */
    val role: AttendanceRole = AttendanceRole.OTHER,

    // Own outcome totals for the current calendar month, from GET /attendance/me/recap. Null while
    // it loads or when it failed — the strip hides rather than showing zeroes that read as "absent".
    val recap: AttendanceRecap? = null,
    /** The period [recap] covers, e.g. "Juli 2026" — formatted where the range is built, not re-parsed here. */
    val recapPeriodLabel: String = "",

    // Reason selection (outside-zone bypass), rendered entirely from config.reasons.
    // Chosen inline on the card itself now — no separate draft/confirm step.
    val selectedReason: AttendanceReason? = null,
    // Justification text for that reason — a DISTINCT field from [memo] below. They used to
    // share one field, but zone status can flip while the user is mid-fill (especially near a
    // geofence edge, now that ZoneDetector tolerates GPS accuracy), which silently swapped one
    // field's text into the other. Keeping them separate means a flip just hides/shows a section
    // without mutating what's in it.
    val reasonNote: String = "",
    // The reason + keterangan now live in a bottom sheet rather than a DropdownMenu wedged into the
    // card. Both fields still write straight through to the state above, so opening or dismissing
    // the sheet never discards a half-finished note.
    val isReasonSheetVisible: Boolean = false,

    // Button states
    val isClockInEnabled: Boolean = false,
    val isClockOutEnabled: Boolean = false,

    // Photo & Memo
    val capturedPhotoUri: Uri? = null,
    // General optional note — the "Catatan (opsional)" field, hidden while [reasonNote]'s
    // section is showing instead of edited alongside it.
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

    /**
     * Whether the screen is working the check-out gate rather than the check-in one.
     *
     * This exact expression used to be recomputed independently inside AttendanceContent,
     * PresenceCard and ClockActionButton — which is how the reason picker drifted out of sync with
     * the CTA in the first place. It lives here once now, and everything reads it.
     */
    val isCheckOutMode: Boolean
        get() = hasClockedIn || (!hasClockedOut && hasEnteredClockOutPeriod)

    /**
     * Nothing left to do today. The action bar and the requirement checklist both read this, so the
     * bar can't report a finished day while the checklist is still asking for a photo.
     */
    val isDayComplete: Boolean
        get() = hasClockedOut || activeSlot?.state == SlotState.DONE

    /**
     * A reason justifies a punch made from outside the zone — so it's needed whenever a punch is
     * actually on offer from out there, at either gate.
     *
     * This used to read `!isCheckOutMode && …`, which made check-out from outside the zone
     * unreachable: no reason row appeared, the action bar still offered a live "Presensi selesai",
     * and the tap died in `performClockOut`'s inside-zone gate with a toast. Guru and tendik on
     * dinas luar could check in and then never check out. The punch endpoint takes `reasonCode` on
     * both gates (they share one request schema), so the bypass belongs on both.
     */
    val requiresReason: Boolean
        get() = !isUserInsideZone && !isDayComplete &&
            (activeSlot?.state == SlotState.CHECK_IN || activeSlot?.state == SlotState.CHECK_OUT)

    /**
     * A required photo counts the moment it's captured, not when it finishes uploading — a photo
     * taken offline is already valid evidence, it just hasn't reached the server yet.
     */
    val isPhotoSatisfied: Boolean
        get() = !isPhotoRequired || capturedPhotoUri != null

    /** A reason satisfies the bypass once chosen, plus a keterangan when that reason demands one. */
    val isReasonSatisfied: Boolean
        get() = !requiresReason ||
            selectedReason?.let { !it.requiresEvidence || reasonNote.isNotBlank() } == true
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

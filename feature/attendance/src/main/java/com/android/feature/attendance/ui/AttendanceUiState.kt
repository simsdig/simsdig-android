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
    /**
     * Server-corrected "now" as a second-of-day. The day arc positions its fill, its marker and
     * its countdown against this — never the raw device wall clock, same trust rule the old
     * ticker followed.
     */
    val nowSecondOfDay: Int = -1,

    // Bootstrap config — everything rendered below is driven by this, never hardcoded.
    val config: AttendanceConfig? = null,
    /**
     * Why the config never arrived, when nothing else is on screen to work with.
     *
     * Set only while [config] is still null: a failed refresh over a screen that already has one
     * stays a toast, because everything on it is still true. Without a config there is no slot, and
     * the punch button reads its whole enabled state from the slot — so the failure used to surface
     * as a toast that vanished, leaving a dead button and no way to know why.
     */
    val configError: String? = null,
    // The caller's group today — `/me/config` sends at most one. Its `window` is the schedule in
    // force, and its `schedules` every shift of the day.
    val activeSlot: AttendanceSlot? = null,
    /**
     * The weekly schedule and the holidays (SG-200), fresh or saved — what the schedule sheet lists.
     * Null until one has been read: the sheet then shows today's schedules from [activeSlot].
     */
    val week: AttendanceWeek? = null,

    // Derived from activeSlot.state/checkInAt/checkOutAt — kept as booleans/strings so the
    // existing ClockActionButton/PresenceCard widgets don't need to change shape.
    val hasClockedIn: Boolean = false,
    val hasClockedOut: Boolean = false,
    val clockInTime: String? = null,
    val clockOutTime: String? = null,

    // What was actually sent with today's punches, so the screen can show it back.
    //
    // The photo has no server-side source at all (see [AttendancePunchEvidence]), so it is read from
    // the device; [todayRecord] is the server's own copy of the day, which is what keeps the note
    // and the declared status on screen after a refresh, a relaunch, or a punch made on another
    // device. These two used to be a pair of `checkInMemo`/`checkOutMemo` strings set only in the
    // moment a punch succeeded — nothing rendered them, and a refresh erased them.
    val checkInEvidence: AttendancePunchEvidence? = null,
    val checkOutEvidence: AttendancePunchEvidence? = null,
    val todayRecord: AttendanceRecord? = null,

    /**
     * Offline punches the replay worker sent and the server refused, still unacknowledged.
     *
     * These used to be deleted where they failed, so someone who punched in with no signal and was
     * refused at replay for a closed window saw nothing at all and was marked Alpa. They are read
     * from disk on every refresh and stay until dismissed — see [AttendanceFailedPunch].
     */
    val failedPunches: List<AttendanceFailedPunch> = emptyList(),

    /**
     * Today's punches tapped offline and still in the queue — the timeline shows them greyed with
     * the cloud-slash icon (Figma "Offline (queued)") instead of as never having happened.
     */
    val queuedCheckIn: QueuedPunchUi? = null,
    val queuedCheckOut: QueuedPunchUi? = null,

    /**
     * Today's declared status, when there is one: what Figma "Card / Leave" lists. Null on an
     * ordinary day. The range and the photo are loaded alongside [todayRecord].
     */
    val leave: LeaveUi? = null,

    /** The location permission is not granted (or only the approximate one is). */
    val isLocationPermissionMissing: Boolean = false,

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

    // The month's recap is deliberately absent here: it belongs to the history screen, which loads
    // its own. This screen answers what to do now, and carrying a monthly tally meant one more
    // request on every open and every pull-to-refresh for something nobody came here to read.

    // The outside-zone reason picker is gone (SG-104): a punch carries no status any more, and both
    // gates are refused from outside every zone. Izin, Sakit, Dinas Luar and Cuti are filed on their
    // own screen instead — see AttendanceSubmissionScreen.

    // Periodic taps recorded from this screen today, as minutes of the school day, so the period
    // that already has one stops asking. Server-side coverage is the truth; this only keeps the
    // card from asking twice in one period. [periodicTapDate] scopes them to their day.
    val periodicTapMinutes: List<Int> = emptyList(),
    val periodicTapDate: String? = null,
    /** Periods met and owed today, as the last periodic tap's response counted them. */
    val periodicMet: Int? = null,
    val periodicRequired: Int? = null,
    val isPeriodicSubmitting: Boolean = false,

    // Button states
    val isClockInEnabled: Boolean = false,
    val isClockOutEnabled: Boolean = false,

    // Photo & Memo
    val capturedPhotoUri: Uri? = null,
    // The optional "Catatan (opsional)" note sent with the punch.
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
    /**
     * Today's school-calendar closure, or null on an ordinary day.
     *
     * Read straight off the payload rather than inferred from an empty [config]'s slot list: the
     * server publishes it precisely so the screen can name the day instead of reporting the missing
     * obligation as a broken assignment.
     */
    val holiday: AttendanceHoliday?
        get() = config?.holiday

    /**
     * The calendar closed today and nothing was kept running — there is no punch to make, so the
     * screen drops the whole punch flow and says Libur.
     *
     * The `activeSlot == null` half matters: an explicit attendance-calendar override can keep a slot
     * alive on a holiday, and that day still has a button to press. The holiday is then an
     * explanation shown alongside it, never a reason to hide it.
     */
    val isHolidayWithoutObligation: Boolean
        get() = holiday != null && activeSlot == null

    /**
     * The config arrived and owes nothing today — no schedule for the reader's group (KB SG-A-12
     * rule 12), a holiday it follows, or no group at all. The server sends no slot then, rather
     * than one reported closed, so there is no button to show.
     */
    val hasNoObligationToday: Boolean
        get() = config != null && activeSlot == null

    /**
     * Nothing to drive the punch flow: no window, no slot, no requirements to check off.
     *
     * Read by the content and by the action bar, so the bar cannot offer a button over a screen
     * that is explaining why there isn't one — the same rule [isHolidayWithoutObligation] follows.
     */
    val isConfigUnavailable: Boolean
        get() = configError != null

    /**
     * The config request failed.
     *
     * A config already on screen survives it — every window and slot on it is still what the server
     * last said, and the reader can still punch — so the failure is only recorded when there is
     * nothing to fall back on. That is also the line the caller uses to decide between a toast and
     * the card: they must agree, so the rule lives here.
     */
    fun onConfigFailure(message: String): AttendanceUiState = copy(
        isLoading = false,
        hasLoadedConfig = true,
        configError = message.takeIf { config == null }
    )

    /**
     * The schedule's own photo policy — the server's rule (`photoPolicy` `REQUIRED`), judged from the
     * schedule in force and never raised here: a punch no longer declares a status, so there is
     * nothing left to raise it for.
     */
    val isPhotoRequired: Boolean
        get() = activeSlot?.photoPolicy == PhotoPolicy.REQUIRED

    /**
     * What this reader may file for themselves — Izin, Sakit and, for a teacher or staff member,
     * Dinas Luar and Cuti — exactly as `/me/config` offers it. Nothing is filtered here: the server
     * already narrowed the list to the reader's roles (a student never gets Dinas Luar or Cuti), and
     * re-implementing that rule client-side could only disagree with it.
     */
    val submittableStatuses: List<SubmittableStatus>
        get() = config?.submittableStatuses.orEmpty()

    /** Whether to offer "Tidak bisa hadir?" at all. */
    val canReportAbsence: Boolean
        get() = submittableStatuses.isNotEmpty()

    /**
     * Every schedule of the day, earliest first. Shown only when there is more than one — a single
     * shift is already the arc's own window.
     */
    val todaySchedules: List<AttendanceSchedule>
        get() = activeSlot?.schedules.orEmpty()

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
     * Whether the gate left before any arrival is the departure: the school settles a missed check-in
     * through the departure alone and check-in has closed. Core's `resolveSlotState` takes the
     * departure leg on the same condition, so a NOT_OPEN or CLOSED it sends then is the departure's,
     * not the arrival's (SG-217).
     */
    val isDepartureWithoutArrival: Boolean
        get() {
            val slot = activeSlot ?: return false
            if (config?.allowCheckOutWithoutCheckIn != true || !slot.requiresCheckOut || nowSecondOfDay < 0) return false
            val checkInCloses = OfflineDay.minutesOf(slot.window.checkInCloseAt) ?: return false
            return nowSecondOfDay / 60 > checkInCloses
        }

    /**
     * Nothing left to do today. The action bar and the requirement checklist both read this, so the
     * bar can't report a finished day while the checklist is still asking for a photo.
     */
    val isDayComplete: Boolean
        get() = hasClockedOut || activeSlot?.state == SlotState.DONE

    /**
     * A gate is open, the reader is outside every zone, and there is nothing on this screen that
     * changes either fact.
     *
     * Both punches have one rule (KB SG-A-12 rule 34): from inside a zone, unless the schedule asks
     * for no location. The reason that used to let an arrival through from outside is gone — a punch
     * carries no status any more — so this is not a requirement to satisfy but a state to report:
     * the action bar greys out and says where the punch has to be made from, and someone who cannot
     * come files Izin, Sakit, Dinas Luar or Cuti instead.
     */
    val isBlockedByZone: Boolean
        get() = !isUserInsideZone && !isDayComplete &&
            (activeSlot?.state == SlotState.CHECK_IN || activeSlot?.state == SlotState.CHECK_OUT)

    /**
     * A required photo counts the moment it's captured, not when it finishes uploading — a photo
     * taken offline is already valid evidence, it just hasn't reached the server yet.
     */
    val isPhotoSatisfied: Boolean
        get() = !isPhotoRequired || capturedPhotoUri != null

    /**
     * Today's status when somebody declared it — a letter's Dinas Luar or Dispensasi, which a punch
     * does not move, or an admin's correction — or null on an ordinary punched day.
     */
    val todayStatusLabel: String?
        get() = todayRecord?.outcome?.takeIf { it.isDeclared }?.label

    /**
     * The day's note as the server holds it — one per record, not per gate.
     *
     * Both punches write to the same field, so this is shown once for the day rather than attributed
     * to a gate; a note the device still remembers per gate is rendered on that gate's row instead.
     */
    val todayNote: String?
        get() = todayRecord?.note?.takeIf { it.isNotBlank() }

    /** Whether there is anything to show at all — no punch today means no evidence card. */
    val hasPunchEvidence: Boolean
        get() = (hasClockedIn || hasClockedOut) &&
            (checkInEvidence != null || checkOutEvidence != null || todayNote != null || todayStatusLabel != null)

    /** The periodic tap today's schedule asks for, or null. See [PeriodicTapSchedule]. */
    val periodicSchedule: PeriodicTapSchedule?
        get() = PeriodicTapSchedule.from(activeSlot?.window)

    /**
     * The period the school day is in right now, while the schedule asks for periodic taps and the
     * day is one the reader is at school for. A declared day (Sakit, Dinas Luar, a letter) owes no
     * tap on the premises, so it asks for none, and neither does a day already checked out of: the
     * reader has left, and a tap from outside the zone is refused anyway. Checked out, not
     * [isDayComplete]: a schedule that needs no departure is DONE from the arrival on, with the
     * school day still running.
     */
    val currentPeriod: PeriodicPeriod?
        get() {
            if (nowSecondOfDay < 0 || activeSlot == null || hasClockedOut) return null
            if (todayRecord?.outcome?.isDeclared == true) return null
            return periodicSchedule?.periodAt(nowSecondOfDay / 60)
        }

    /** A tap from this screen already landed in the current period. */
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

    /** The server refused a punch: Figma "Rejected", a dialog with the server's reason. */
    data class ShowRejected(val message: String) : AttendanceEffect
}

package com.android.feature.attendance.ui

import android.net.Uri
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.data.local.AttendanceFailedPunch
import com.android.feature.attendance.data.local.AttendancePunchEvidence
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.attendance.domain.model.AttendanceReason
import com.android.feature.attendance.domain.model.AttendanceRecap
import com.android.feature.attendance.domain.model.AttendanceRecord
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
    /**
     * Why the config never arrived, when nothing else is on screen to work with.
     *
     * Set only while [config] is still null: a failed refresh over a screen that already has one
     * stays a toast, because everything on it is still true. Without a config there is no slot, and
     * the punch button reads its whole enabled state from the slot — so the failure used to surface
     * as a toast that vanished, leaving a dead button and no way to know why.
     */
    val configError: String? = null,
    // Today only ever surfaces one DAILY slot; picking the first keeps this a single-button
    // screen while staying forward-compatible with a future PRAYER slot without a redesign.
    val activeSlot: AttendanceSlot? = null,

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
     * The slot's policy is the floor; declaring a status raises it.
     *
     * Every declared status needs a photo, not only the ones carrying `requiresEvidence` — `SICK`,
     * `OFFICIAL_DUTY` and `DISPENSATION` set that flag but `PERMIT` ("Izin") leaves it at its
     * default of false, so the server would take an Izin with no evidence at all. The school wants a
     * photo behind every claim of being elsewhere, and iOS asks for one on all of them.
     *
     * Being stricter than the server is safe in this direction only: a punch this blocks would have
     * been accepted, never the reverse, so no request is ever refused because of it.
     */
    val isPhotoRequired: Boolean
        get() = activeSlot?.photoPolicy == PhotoPolicy.REQUIRED || selectedReason != null

    /**
     * The statuses this reader may actually declare about themselves — the server's catalogue,
     * verbatim.
     *
     * Nothing is filtered here. `/me/config` returns `reasons` already narrowed to what this caller
     * may submit: `allowSelfSubmit` drops Cuti, and `appliesToRoles` keeps Dinas Luar to GTK and
     * Dispensasi to students. Re-implementing either rule client-side could only disagree with the
     * server about it.
     *
     * One code used to be dropped here: `UNEXCUSED` ("Tanpa Keterangan"), a verdict rather than a
     * declaration, which the catalogue published anyway because that row left `allowSelfSubmit` at
     * its default. CR-613 retired the row itself, along with `FORCE_MAJEURE`, so the exception has
     * nothing left to catch.
     */
    val selectableReasons: List<AttendanceReason>
        get() = config?.reasons.orEmpty()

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
     * A reason justifies an *arrival* made from outside the zone. Only an arrival — CR-611.
     *
     * `/me/check-out` now rejects `reasonCode` outright (E-170034): a reason resolves the day's
     * verdict regardless of punches, so one accepted on the way out would let a departure overwrite
     * what the morning already settled. The two gates used to share one request schema, and this
     * predicate covered both because of it; offering the picker at the check-out gate now would only
     * collect a value the server refuses.
     *
     * The zone rule that remains is [isCheckOutBlockedByZone] — a departure has to come from inside
     * the fence, and no reason substitutes for that.
     */
    val requiresReason: Boolean
        get() = !isUserInsideZone && !isDayComplete && activeSlot?.state == SlotState.CHECK_IN

    /**
     * The check-out gate is open, the reader is outside the fence, and there is nothing on this
     * screen that changes either fact.
     *
     * A departure has exactly one rule — come from inside a zone — and since CR-611 there is no
     * reason that can stand in for it. So this is not a requirement to satisfy but a state to
     * report: the action bar greys out and says where the punch has to be made from, rather than
     * pointing at a picker whose result would come back 422. A forgotten check-out therefore stays
     * forgotten by design; the day still resolves to Hadir off the morning's punch, with
     * `missingCheckOut` flagged for whoever reads the report.
     */
    val isCheckOutBlockedByZone: Boolean
        get() = !isUserInsideZone && !isDayComplete && activeSlot?.state == SlotState.CHECK_OUT

    /**
     * A required photo counts the moment it's captured, not when it finishes uploading — a photo
     * taken offline is already valid evidence, it just hasn't reached the server yet.
     */
    val isPhotoSatisfied: Boolean
        get() = !isPhotoRequired || capturedPhotoUri != null

    /**
     * A declared status satisfies the outside-zone requirement the moment one is chosen.
     *
     * A written keterangan used to be mandatory alongside it whenever the reason carried
     * `requiresEvidence` — a rule this client invented. The contract defines `requiresEvidence` as
     * "forces a photo, overriding the slot policy upward", and says nothing about text; the iOS
     * client asks only for the photo and labels the text "Catatan (opsional)". So the note is
     * optional here too, and [isPhotoSatisfied] carries what the reason actually demands.
     */
    val isReasonSatisfied: Boolean
        get() = !requiresReason || selectedReason != null

    /**
     * The status the server actually filed today under, resolved through the catalogue that named it.
     *
     * The record carries a `reasonId` and no label — the names live in `config.reasons`, which is the
     * same list the picker is built from, so a school renaming a reason renames it here too.
     */
    val todayReasonLabel: String?
        get() = todayRecord?.reasonId?.let { id -> config?.reasons?.firstOrNull { it.id == id }?.label }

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
            (checkInEvidence != null || checkOutEvidence != null || todayNote != null || todayReasonLabel != null)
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

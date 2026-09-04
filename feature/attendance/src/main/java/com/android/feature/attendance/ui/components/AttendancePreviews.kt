package com.android.feature.attendance.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceReason
import com.android.feature.attendance.domain.model.AttendanceRecap
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.HolidayKind
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow
import com.android.feature.attendance.ui.AttendanceRole
import com.android.feature.attendance.ui.AttendanceUiState
import com.android.feature.attendance.ui.LocationFetchState
import com.android.feature.attendance.ui.history.AttendanceHistoryContent
import com.android.feature.attendance.ui.history.AttendanceHistoryUiState

// ============================================================================
// Previews for the redesigned presensi surfaces, on the real body colour so the
// paper cards read the way they will in the app. Every state that changes the
// hero's shape is here — the states are the design.
// ============================================================================

// The catalogue as the server's own seed spells it, minus what `/me/config` filters out before the
// app ever sees it: Cuti never reaches a self-punch (`allowSelfSubmit = false`), and Dispensasi and
// Dinas Luar are role-scoped, so no single reader is offered both.
private val previewReasons = listOf(
    AttendanceReason(id = "1", code = "PERMIT", label = "Izin", requiresEvidence = false),
    AttendanceReason(id = "2", code = "SICK", label = "Sakit", requiresEvidence = true),
    AttendanceReason(id = "3", code = "OFFICIAL_DUTY", label = "Dinas Luar", requiresEvidence = true)
)

private fun previewWindow(
    checkInOpenAt: String? = "06:30",
    startAt: String? = "07:00",
    checkInCloseAt: String? = "07:30",
    checkOutOpenAt: String? = "15:00",
    endAt: String? = "15:00",
    checkOutCloseAt: String? = "16:30"
) = SlotWindow(
    checkInOpenAt = checkInOpenAt,
    startAt = startAt,
    checkInCloseAt = checkInCloseAt,
    checkOutOpenAt = checkOutOpenAt,
    endAt = endAt,
    checkOutCloseAt = checkOutCloseAt
)

private fun previewSlot(
    state: SlotState = SlotState.CHECK_IN,
    photoPolicy: PhotoPolicy = PhotoPolicy.OPTIONAL,
    window: SlotWindow = previewWindow()
) = AttendanceSlot(
    slotId = "slot-1",
    code = "DAILY",
    label = "Presensi Harian",
    kind = SlotKind.DAILY,
    requiresCheckOut = true,
    requiresGeofence = true,
    photoPolicy = photoPolicy,
    window = window,
    state = state,
    outcome = null,
    checkInAt = null,
    checkOutAt = null
)

private fun previewState(
    at: String = "06:52",
    date: String = "Selasa, 7 Juli 2026",
    slot: AttendanceSlot? = previewSlot(),
    role: AttendanceRole = AttendanceRole.STUDENT,
    insideZone: Boolean = true,
    clockInTime: String? = null,
    clockOutTime: String? = null,
    locationState: LocationFetchState = LocationFetchState.Success,
    accuracy: Float? = 12f,
    mockLocation: Boolean = false,
    selectedReason: AttendanceReason? = null,
    reasonNote: String = "",
    memo: String = "",
    cameraAvailable: Boolean = true,
    holiday: AttendanceHoliday? = null
): AttendanceUiState {
    val (h, m) = at.split(':').map { it.toInt() }
    return AttendanceUiState(
        currentDate = date,
        nowSecondOfDay = h * 3600 + m * 60,
        config = AttendanceConfig(
            serverTime = "2026-07-07T00:00:00.000Z",
            timeZone = "Asia/Makassar",
            holiday = holiday,
            zones = emptyList(),
            slots = listOfNotNull(slot),
            reasons = previewReasons
        ),
        activeSlot = slot,
        role = role,
        userName = "Fauzan Gifari",
        locationState = locationState,
        accuracy = accuracy,
        isMockLocationDetected = mockLocation,
        isUserInsideZone = insideZone,
        hasClockedIn = clockInTime != null,
        hasClockedOut = clockOutTime != null,
        clockInTime = clockInTime,
        clockOutTime = clockOutTime,
        hasEnteredClockOutPeriod = slot?.state == SlotState.CHECK_OUT,
        isWithinClockInWindow = slot?.state == SlotState.CHECK_IN,
        isWithinClockOutWindow = slot?.state == SlotState.CHECK_OUT,
        selectedReason = selectedReason,
        reasonNote = reasonNote,
        memo = memo,
        isCameraAvailable = cameraAvailable
    )
}

/**
 * The check-out gate, from outside the fence — the one state on this screen with no way through.
 *
 * A departure takes no reason (CR-611), so the fence is the whole rule and nothing here unlocks it.
 * The design job is to say so and to say the day still counts, not to offer a step.
 */
private fun leavingFromOutside(role: AttendanceRole = AttendanceRole.TEACHER) = previewState(
    at = "15:20",
    slot = previewSlot(state = SlotState.CHECK_OUT),
    role = role,
    insideZone = false,
    clockInTime = "06:53"
)

@Composable
private fun PreviewCanvas(content: @Composable () -> Unit) {
    CoreAppTheme {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BackgroundBodySolid)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            content()
        }
    }
}

@Preview(name = "Kartu presensi — alur normal", showBackground = true, widthDp = 380, heightDp = 1500)
@Composable
private fun DayArcCardHappyPathPreview() {
    PreviewCanvas {
        // Window open, inside the zone, nothing punched — the arc barely started.
        DayArcCard(uiState = previewState(at = "06:52"), onRetryLocation = {})

        // Past the start time: still actionable, now warning that it counts as late.
        DayArcCard(uiState = previewState(at = "07:14"), onRetryLocation = {})

        // Checked in, mid-day, waiting for the check-out window to open.
        DayArcCard(
            uiState = previewState(
                at = "11:20",
                slot = previewSlot(state = SlotState.NOT_OPEN),
                clockInTime = "06:53"
            ),
            onRetryLocation = {}
        )

        // Check-out window open — the metric is time spent at school.
        DayArcCard(
            uiState = previewState(
                at = "15:06",
                slot = previewSlot(state = SlotState.CHECK_OUT),
                clockInTime = "06:53"
            ),
            onRetryLocation = {}
        )

        // Done. Both beads filled, the marker gone, the day measured.
        DayArcCard(
            uiState = previewState(
                at = "15:34",
                slot = previewSlot(state = SlotState.DONE),
                clockInTime = "06:53",
                clockOutTime = "15:12"
            ),
            onRetryLocation = {}
        )
    }
}

@Preview(name = "Kartu presensi — kondisi tepi", showBackground = true, widthDp = 380, heightDp = 1500)
@Composable
private fun DayArcCardEdgeCasesPreview() {
    PreviewCanvas {
        // Outside the zone as a student: an exception, so it reads as one.
        DayArcCard(uiState = previewState(insideZone = false), onRetryLocation = {})

        // The same position as a teacher: routine dinas luar, reported in a neutral tone.
        DayArcCard(
            uiState = previewState(insideZone = false, role = AttendanceRole.TEACHER),
            onRetryLocation = {}
        )

        // Before the window opens.
        DayArcCard(
            uiState = previewState(at = "05:40", slot = previewSlot(state = SlotState.NOT_OPEN)),
            onRetryLocation = {}
        )

        // Missed entirely.
        DayArcCard(
            uiState = previewState(at = "17:40", slot = previewSlot(state = SlotState.CLOSED)),
            onRetryLocation = {}
        )

        // Leaving from off site: the check-out gate is open but the reader is outside the fence, so
        // the card reports that rather than a flat "ready" — and there is no reason to offer.
        DayArcCard(uiState = leavingFromOutside(), onRetryLocation = {})

        // Fake GPS: outranks every gate, and the strip is the retry.
        DayArcCard(
            uiState = previewState(mockLocation = true, locationState = LocationFetchState.Error),
            onRetryLocation = {}
        )

        // No window times from the server — same words, no invented geometry.
        DayArcCard(
            uiState = previewState(
                slot = previewSlot(
                    window = previewWindow(
                        checkInOpenAt = null,
                        checkInCloseAt = null,
                        endAt = null,
                        checkOutCloseAt = null
                    )
                )
            ),
            onRetryLocation = {}
        )
    }
}

@Preview(name = "Syarat presensi", showBackground = true, widthDp = 380, heightDp = 900)
@Composable
private fun RequirementChecklistPreview() {
    PreviewCanvas {
        // Inside the zone, photo optional: just the two quiet rows.
        RequirementChecklist(
            uiState = previewState(),
            onCapturePhoto = {},
            onRemovePhoto = {},
            onOpenReasonPicker = {},
            onMemoChanged = {}
        )

        // Photo mandated by the slot's own policy.
        RequirementChecklist(
            uiState = previewState(slot = previewSlot(photoPolicy = PhotoPolicy.REQUIRED)),
            onCapturePhoto = {},
            onRemovePhoto = {},
            onOpenReasonPicker = {},
            onMemoChanged = {}
        )

        // Outside the zone, nothing chosen yet.
        RequirementChecklist(
            uiState = previewState(insideZone = false),
            onCapturePhoto = {},
            onRemovePhoto = {},
            onOpenReasonPicker = {},
            onMemoChanged = {}
        )

        // A reason that demands evidence, keterangan still empty.
        RequirementChecklist(
            uiState = previewState(insideZone = false, selectedReason = previewReasons[1]),
            onCapturePhoto = {},
            onRemovePhoto = {},
            onOpenReasonPicker = {},
            onMemoChanged = {}
        )

        // At the check-out gate from outside the fence: no reason row at all — a departure cannot
        // declare one, so the group falls back to the ordinary photo and catatan rows.
        RequirementChecklist(
            uiState = leavingFromOutside(),
            onCapturePhoto = {},
            onRemovePhoto = {},
            onOpenReasonPicker = {},
            onMemoChanged = {}
        )

        // Satisfied, as a teacher — the group is titled for dinas luar.
        RequirementChecklist(
            uiState = previewState(
                insideZone = false,
                role = AttendanceRole.TEACHER,
                selectedReason = previewReasons[1],
                reasonNote = "Rapat dinas di Dinas Pendidikan Kota."
            ),
            onCapturePhoto = {},
            onRemovePhoto = {},
            onOpenReasonPicker = {},
            onMemoChanged = {}
        )
    }
}

@Preview(name = "Action bar", showBackground = true, widthDp = 380, heightDp = 900)
@Composable
private fun AttendanceActionBarPreview() {
    CoreAppTheme {
        Column(
            modifier = Modifier.fillMaxWidth().background(BackgroundBodySolid),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Ready: the label is the action and nothing else.
            AttendanceActionBar(previewState(), {}, {}, {}, {})

            // Not open yet: greyed out, and the note says when.
            AttendanceActionBar(
                previewState(at = "05:40", slot = previewSlot(state = SlotState.NOT_OPEN)),
                {}, {}, {}, {}
            )

            // Outside the zone: live, because tapping does exactly what the label says.
            AttendanceActionBar(previewState(insideZone = false), {}, {}, {}, {})

            // Photo mandated: the button becomes the camera.
            AttendanceActionBar(
                previewState(slot = previewSlot(photoPolicy = PhotoPolicy.REQUIRED)),
                {}, {}, {}, {}
            )

            // Check-out.
            AttendanceActionBar(
                previewState(
                    at = "15:06",
                    slot = previewSlot(state = SlotState.CHECK_OUT),
                    clockInTime = "06:53"
                ),
                {}, {}, {}, {}
            )

            // Check-out from outside the fence: greyed out, because no tap here helps — and the note
            // carries the reassurance, since the morning already made the day count.
            AttendanceActionBar(leavingFromOutside(), {}, {}, {}, {})

            // The same block for a student. The CTA now reads "Presensi pulang" for every role; what
            // still differs here is the note, which names the reader ("Kamu di luar area sekolah")
            // instead of the place, because leaving the fence is off-script for a student.
            AttendanceActionBar(leavingFromOutside(role = AttendanceRole.STUDENT), {}, {}, {}, {})

            // Photo mandated but the camera is unavailable: blocked, with the actual cause.
            AttendanceActionBar(
                previewState(
                    slot = previewSlot(photoPolicy = PhotoPolicy.REQUIRED),
                    cameraAvailable = false
                ),
                {}, {}, {}, {}
            )

            // Finished: a confirmation where the button was.
            AttendanceActionBar(
                previewState(
                    at = "15:34",
                    slot = previewSlot(state = SlotState.DONE),
                    clockInTime = "06:53",
                    clockOutTime = "15:12"
                ),
                {}, {}, {}, {}
            )
        }
    }
}

@Preview(name = "Libur", showBackground = true, widthDp = 380, heightDp = 700)
@Composable
private fun HolidayPreview() {
    PreviewCanvas {
        // The day the calendar closed: no arc, no checklist, no button — the day named instead.
        HolidayCard(
            holiday = AttendanceHoliday(
                date = "2026-08-17",
                kind = HolidayKind.NATIONAL_HOLIDAY,
                title = "Hari Kemerdekaan Republik Indonesia"
            ),
            dateLabel = "Senin, 17 Agustus 2026"
        )

        HolidayCard(
            holiday = AttendanceHoliday(
                date = "2026-08-18",
                kind = HolidayKind.SCHOOL_HOLIDAY,
                title = "Libur semester ganjil"
            ),
            dateLabel = "Selasa, 18 Agustus 2026"
        )

        // A holiday an attendance-calendar override punched through: the punch flow stays and this
        // sits above it.
        HolidayBanner(
            holiday = AttendanceHoliday(
                date = "2026-08-17",
                kind = HolidayKind.NATIONAL_HOLIDAY,
                title = "Hari Kemerdekaan Republik Indonesia"
            )
        )

        DayArcCard(
            uiState = previewState(
                holiday = AttendanceHoliday(
                    date = "2026-08-17",
                    kind = HolidayKind.NATIONAL_HOLIDAY,
                    title = "Hari Kemerdekaan Republik Indonesia"
                )
            ),
            onRetryLocation = {}
        )
    }
}

@Preview(name = "Config gagal dimuat", showBackground = true, widthDp = 380, heightDp = 500)
@Composable
private fun ConfigErrorPreview() {
    PreviewCanvas {
        // What the screen shows instead of an arc with no window and a button that does nothing.
        ConfigErrorCard(
            message = "Masalah koneksi internet",
            onRetry = {}
        )

        ConfigErrorCard(
            message = "Terjadi kesalahan server",
            onRetry = {}
        )
    }
}

@Preview(name = "Rekap bulan", showBackground = true, widthDp = 380, heightDp = 600)
@Composable
private fun MonthRecapCardPreview() {
    PreviewCanvas {
        MonthRecapCard(
            recap = AttendanceRecap(
                from = "2026-07-01",
                to = "2026-07-31",
                pending = 1,
                present = 18,
                permit = 2,
                absent = 1,
                late = 3,
                total = 22
            ),
            monthLabel = "Juli 2026"
        )

        // A clean month: no absence segment to draw at all.
        MonthRecapCard(
            recap = AttendanceRecap(
                from = "2026-06-01",
                to = "2026-06-30",
                present = 21,
                total = 21
            ),
            monthLabel = "Juni 2026"
        )

        // Nothing recorded yet, or the endpoint failed.
        MonthRecapCard(recap = null, monthLabel = "Agustus 2026")
    }
}

// ============================================================================
// Large-screen previews (SG-39). Compact must look exactly as the previews above
// do; MEDIUM and EXPANDED are what a tablet gets.
// ============================================================================

/**
 * The punch flow's bounded column.
 *
 * `AttendanceContent` itself cannot be previewed — it registers a camera launcher, and a `@Preview`
 * has no `ActivityResultRegistryOwner` — so this carries the same `contentWidth()` the screen puts
 * on its scrolling column, over the cards that column holds. If the cap moves there, move it here.
 */
@AdaptivePreviews
@Composable
private fun AttendancePunchFlowAdaptivePreview() {
    CoreAppTheme(darkTheme = false) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BackgroundBodySolid)
                .padding(20.dp)
                .contentWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            DayArcCard(uiState = previewState(insideZone = false), onRetryLocation = {})
            RequirementChecklist(
                uiState = previewState(insideZone = false),
                onCapturePhoto = {},
                onRemovePhoto = {},
                onOpenReasonPicker = {},
                onMemoChanged = {}
            )
        }
    }
}

/** The bar's surface stays full-bleed; the button and its note stay a bounded, centred strip. */
@AdaptivePreviews
@Composable
private fun AttendanceActionBarAdaptivePreview() {
    CoreAppTheme(darkTheme = false) {
        Column(
            modifier = Modifier.fillMaxWidth().background(BackgroundBodySolid),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AttendanceActionBar(previewState(), {}, {}, {}, {})
            AttendanceActionBar(previewState(insideZone = false), {}, {}, {}, {})
            AttendanceActionBar(leavingFromOutside(), {}, {}, {}, {})
        }
    }
}

/** The legend goes from two stacked half-empty lines to one line under the meter. */
@AdaptivePreviews
@Composable
private fun MonthRecapCardAdaptivePreview() {
    PreviewCanvas {
        MonthRecapCard(
            recap = AttendanceRecap(
                from = "2026-07-01",
                to = "2026-07-31",
                pending = 1,
                present = 18,
                permit = 2,
                absent = 1,
                late = 3,
                total = 22
            ),
            monthLabel = "Juli 2026"
        )
    }
}

private fun previewRecord(
    day: Int,
    outcome: AttendanceOutcome,
    checkInAt: String? = null,
    checkOutAt: String? = null,
    isLate: Boolean = false,
    lateMinutes: Int = 0,
    missingCheckOut: Boolean = false,
    workMinutes: Int? = null,
    note: String? = null
) = AttendanceRecord(
    id = "record-$day",
    date = "2026-07-%02d".format(day),
    slotId = "slot-1",
    outcome = outcome,
    reasonId = null,
    checkInAt = checkInAt,
    checkOutAt = checkOutAt,
    isLate = isLate,
    lateMinutes = lateMinutes,
    isEarlyLeave = false,
    earlyLeaveMinutes = 0,
    missingCheckIn = checkInAt == null,
    missingCheckOut = missingCheckOut,
    workMinutes = workMinutes,
    note = note
)

private val previewHistory = listOf(
    previewRecord(1, AttendanceOutcome.PRESENT, "2026-07-01T06:51:00+08:00", "2026-07-01T15:12:00+08:00", workMinutes = 501),
    previewRecord(2, AttendanceOutcome.PRESENT, "2026-07-02T07:09:00+08:00", "2026-07-02T15:08:00+08:00", isLate = true, lateMinutes = 9, workMinutes = 479),
    previewRecord(3, AttendanceOutcome.PERMIT, note = "Sakit — surat keterangan dokter terlampir."),
    previewRecord(6, AttendanceOutcome.PRESENT, "2026-07-06T06:44:00+08:00", missingCheckOut = true),
    previewRecord(7, AttendanceOutcome.ABSENT),
    previewRecord(8, AttendanceOutcome.PRESENT, "2026-07-08T06:58:00+08:00", "2026-07-08T15:05:00+08:00", workMinutes = 487),
    previewRecord(9, AttendanceOutcome.PENDING, "2026-07-09T06:47:00+08:00")
)

/** Summary above the list at phone and MEDIUM width; beside it from EXPANDED. */
@AdaptivePreviews
@Composable
private fun AttendanceHistoryContentAdaptivePreview() {
    CoreAppTheme(darkTheme = false) {
        AttendanceHistoryContent(
            uiState = AttendanceHistoryUiState(
                attendanceRecords = previewHistory,
                selectedMonth = 7,
                selectedYear = 2026,
                isEndReached = true,
                recap = AttendanceRecap(
                    from = "2026-07-01",
                    to = "2026-07-31",
                    pending = 1,
                    present = 18,
                    permit = 2,
                    absent = 1,
                    late = 3,
                    total = 22
                ),
                recapPeriodLabel = "Juli 2026",
                timeZoneId = "Asia/Makassar"
            ),
            onMonthYearChanged = { _, _ -> },
            onLoadMore = {},
            onRefresh = {},
            onNavigateBack = {}
        )
    }
}

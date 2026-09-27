package com.android.feature.attendance.ui

import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.AttendanceSchedule
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.HolidayKind
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow
import com.android.feature.attendance.domain.model.StatusSource
import com.android.feature.attendance.domain.model.SubmittableStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The screen's derived predicates. These are the properties every widget on the screen branches on,
 * so a wrong one doesn't show up as a wrong pixel — it shows up as an action the user can't complete.
 *
 * The zone rule is where this has moved the most. An arrival from outside the fence used to be let
 * through with a declared reason; SG-104 took the status off the punch altogether, so both gates now
 * have exactly one rule (KB SG-A-12 rule 34): come from inside a zone. The predicate that used to
 * unlock an arrival now only reports the block, at either gate.
 */
class AttendanceUiStateTest {

    private fun window(periodicTapIntervalMinutes: Int? = null) = SlotWindow(
        checkInOpenAt = "06:30",
        startAt = "07:00",
        checkInCloseAt = "07:30",
        checkOutOpenAt = "15:00",
        endAt = "15:00",
        checkOutCloseAt = "16:30",
        periodicTapIntervalMinutes = periodicTapIntervalMinutes
    )

    private fun slot(
        state: SlotState = SlotState.CHECK_IN,
        photoPolicy: PhotoPolicy = PhotoPolicy.OPTIONAL,
        window: SlotWindow = window(),
        schedules: List<AttendanceSchedule> = emptyList()
    ) = AttendanceSlot(
        slotId = "group-1",
        code = "group-1",
        label = "Siswa",
        kind = SlotKind.DAILY,
        requiresCheckOut = true,
        requiresGeofence = true,
        photoPolicy = photoPolicy,
        window = window,
        state = state,
        outcome = null,
        checkInAt = null,
        checkOutAt = null,
        scheduleId = "schedule-1",
        schedules = schedules
    )

    private fun state(
        slotState: SlotState = SlotState.CHECK_IN,
        insideZone: Boolean = true,
        clockedIn: Boolean = false,
        clockedOut: Boolean = false,
        photoPolicy: PhotoPolicy = PhotoPolicy.OPTIONAL
    ) = AttendanceUiState(
        activeSlot = slot(state = slotState, photoPolicy = photoPolicy),
        isUserInsideZone = insideZone,
        hasClockedIn = clockedIn,
        hasClockedOut = clockedOut,
        hasEnteredClockOutPeriod = slotState == SlotState.CHECK_OUT
    )

    private fun config(
        slots: List<AttendanceSlot> = emptyList(),
        holiday: AttendanceHoliday? = null,
        statuses: List<SubmittableStatus> = emptyList()
    ) = AttendanceConfig(
        serverTime = "2026-07-30T07:00:00+08:00",
        timeZone = "Asia/Makassar",
        holiday = holiday,
        zones = emptyList(),
        slots = slots,
        submittableStatuses = statuses
    )

    // ---- one zone rule, at both gates ----------------------------------------

    @Test
    fun `checking in from outside the zone is blocked, with nothing to declare`() {
        // SG-104: a punch carries no status, so there is no reason to collect out here. Izin and
        // Sakit are filed on their own screen instead.
        val arriving = state(insideZone = false)

        assertFalse(arriving.isCheckOutMode)
        assertTrue(arriving.isBlockedByZone)
    }

    @Test
    fun `checking out from outside the zone is blocked the same way`() {
        val leaving = state(slotState = SlotState.CHECK_OUT, insideZone = false, clockedIn = true)

        assertTrue(leaving.isCheckOutMode)
        assertTrue(leaving.isBlockedByZone)
    }

    @Test
    fun `inside the zone neither gate is blocked`() {
        assertFalse(state(insideZone = true).isBlockedByZone)
        assertFalse(state(slotState = SlotState.CHECK_OUT, insideZone = true, clockedIn = true).isBlockedByZone)
    }

    @Test
    fun `a gate the server is not accepting is not reported as a zone block`() {
        // Nothing is on offer at all then, so "Belum waktunya" or "Sudah lewat" owns the message — a
        // zone note under a closed range would name the wrong obstacle.
        assertFalse(state(slotState = SlotState.NOT_OPEN, insideZone = false).isBlockedByZone)
        assertFalse(state(slotState = SlotState.CLOSED, insideZone = false).isBlockedByZone)
    }

    @Test
    fun `a finished day is never reported as blocked by the zone`() {
        assertFalse(
            state(slotState = SlotState.DONE, insideZone = false, clockedIn = true, clockedOut = true)
                .isBlockedByZone
        )
    }

    // ---- day completion -----------------------------------------------------

    @Test
    fun `a slot the server marked done is complete even without a check-out stamp`() {
        // Check-in-only schedules finish this way, and the action bar and the checklist must agree
        // about it — otherwise one reports a finished day while the other still asks for a photo.
        assertTrue(state(slotState = SlotState.DONE, clockedIn = true).isDayComplete)
    }

    // ---- photo --------------------------------------------------------------

    @Test
    fun `a required photo is unsatisfied until one is captured`() {
        assertFalse(state(photoPolicy = PhotoPolicy.REQUIRED).isPhotoSatisfied)
        assertTrue(state(photoPolicy = PhotoPolicy.OPTIONAL).isPhotoSatisfied)
    }

    @Test
    fun `the photo requirement is the schedule's own, and being outside the zone does not raise it`() {
        // It used to be raised by a declared reason. With no status on a punch, the server's
        // `photoPolicy` is the whole rule (KB SG-A-12 rule 35).
        assertFalse(state(insideZone = false).isPhotoRequired)
        assertTrue(state(insideZone = true, photoPolicy = PhotoPolicy.REQUIRED).isPhotoRequired)
    }

    // ---- what the reader may file -------------------------------------------

    @Test
    fun `the statuses on offer are the server's, exactly as they arrived`() {
        // `/me/config` narrows the list by role before the app sees it — a student never gets Dinas
        // Luar or Cuti — and re-implementing that rule here is how the two would come to disagree.
        val izin = SubmittableStatus(AttendanceOutcome.EXCUSED, "Izin", requiresEvidence = true, allowsRange = false)
        val sakit = SubmittableStatus(AttendanceOutcome.SICK, "Sakit", requiresEvidence = true, allowsRange = true)
        val withConfig = state().copy(config = config(statuses = listOf(izin, sakit)))

        assertEquals(listOf(izin, sakit), withConfig.submittableStatuses)
        assertTrue(withConfig.canReportAbsence)
    }

    @Test
    fun `a reader who may file nothing is not offered the way out`() {
        assertFalse(state().copy(config = config()).canReportAbsence)
        assertFalse(AttendanceUiState().canReportAbsence)
    }

    // ---- days that owe nothing ----------------------------------------------

    private val independenceDay = AttendanceHoliday(
        date = "2026-08-17",
        kind = HolidayKind.NATIONAL_HOLIDAY,
        title = "Hari Kemerdekaan Republik Indonesia"
    )

    private fun dayState(holiday: AttendanceHoliday?, slot: AttendanceSlot?) = AttendanceUiState(
        activeSlot = slot,
        config = config(slots = listOfNotNull(slot), holiday = holiday)
    )

    @Test
    fun `a holiday that removed the obligation replaces the punch flow`() {
        val closed = dayState(independenceDay, slot = null)

        assertEquals(independenceDay, closed.holiday)
        assertTrue(closed.isHolidayWithoutObligation)
        assertTrue(closed.hasNoObligationToday)
    }

    @Test
    fun `a group that works through the holiday keeps the punch flow`() {
        // KB SG-A-12 rule 14: a group that does not follow the calendar (a guard) keeps its schedule,
        // so that day has a real button to press and the holiday only explains it.
        val guard = dayState(independenceDay, slot = slot())

        assertEquals(independenceDay, guard.holiday)
        assertFalse(guard.isHolidayWithoutObligation)
        assertFalse(guard.hasNoObligationToday)
    }

    @Test
    fun `a day with no schedule owes nothing and shows no button`() {
        // KB SG-A-12 rule 12: the server sends no slot for a day with no schedule, rather than one
        // reported closed. It is not a holiday, and it is not an error.
        val sunday = dayState(holiday = null, slot = null)

        assertNull(sunday.holiday)
        assertFalse(sunday.isHolidayWithoutObligation)
        assertTrue(sunday.hasNoObligationToday)
    }

    @Test
    fun `a config that has not arrived is not a day without obligation`() {
        assertFalse(AttendanceUiState().hasNoObligationToday)
    }

    @Test
    fun `every schedule of the day is on offer`() {
        val evening = AttendanceSchedule("schedule-2", window())
        val twoShifts = AttendanceUiState(
            activeSlot = slot(schedules = listOf(AttendanceSchedule("schedule-1", window()), evening))
        )

        assertEquals(listOf("schedule-1", "schedule-2"), twoShifts.todaySchedules.map { it.scheduleId })
    }

    // ---- the evidence card ---------------------------------------------------

    private fun record(
        note: String? = null,
        outcome: AttendanceOutcome = AttendanceOutcome.PRESENT,
        statusSource: StatusSource = StatusSource.TAP
    ) = AttendanceRecord(
        id = "rec-1",
        date = "2026-07-30",
        slotId = "group-1",
        outcome = outcome,
        checkInAt = "2026-07-30T07:05:00+08:00",
        checkOutAt = null,
        isLate = false,
        lateMinutes = 0,
        isEarlyLeave = false,
        earlyLeaveMinutes = 0,
        missingCheckIn = false,
        missingCheckOut = true,
        workMinutes = null,
        note = note,
        statusSource = statusSource
    )

    @Test
    fun `a declared day names its status, and an ordinary punched day names none`() {
        // A letter's Dinas Luar stands whatever the phone says (KB SG-A-12 rule 79), so the card says
        // so; a plain Hadir needs no label beside its times.
        val onDuty = state(clockedIn = true).copy(
            todayRecord = record(outcome = AttendanceOutcome.OFFICIAL_DUTY, statusSource = StatusSource.LETTER)
        )
        assertEquals("Dinas Luar", onDuty.todayStatusLabel)
        assertTrue(onDuty.hasPunchEvidence)

        assertNull(state(clockedIn = true).copy(todayRecord = record()).todayStatusLabel)
    }

    @Test
    fun `a blank note is not a note`() {
        assertNull(state(clockedIn = true).copy(todayRecord = record(note = "   ")).todayNote)
        assertEquals("Sakit demam", state(clockedIn = true).copy(todayRecord = record(note = "Sakit demam")).todayNote)
    }

    @Test
    fun `the evidence card stays away until a punch has actually landed`() {
        // Nothing punched yet: a note left over from an earlier state is not evidence of anything.
        assertFalse(state().copy(todayRecord = record(note = "catatan")).hasPunchEvidence)
        // Punched, but nothing was sent with it and the device kept nothing — no card either.
        assertFalse(state(clockedIn = true).hasPunchEvidence)
        // Punched with a note the server holds: enough to show, even on a phone that sent nothing.
        assertTrue(state(clockedIn = true).copy(todayRecord = record(note = "catatan")).hasPunchEvidence)
    }

    // ---- a config that never arrived ---------------------------------------

    @Test
    fun `a failed config with nothing to fall back on takes over the screen`() {
        // No config, so no slot: the punch flow below would be an empty shell around a dead button.
        val failed = AttendanceUiState().onConfigFailure("Masalah koneksi internet")

        assertEquals("Masalah koneksi internet", failed.configError)
        assertTrue(failed.isConfigUnavailable)
        assertTrue(failed.hasLoadedConfig) // still "answered", or the screen waits on a spinner forever
    }

    @Test
    fun `a failed refresh over a config already on screen leaves it alone`() {
        // Every window and slot on screen is still what the server last said, and the reader can
        // still punch — so this stays a toast rather than replacing a usable screen with an error.
        val failed = state().copy(config = config()).onConfigFailure("Masalah koneksi internet")

        assertNull(failed.configError)
        assertFalse(failed.isConfigUnavailable)
        assertEquals(SlotState.CHECK_IN, failed.activeSlot?.state)
    }

    // ---- the periodic tap ----------------------------------------------------

    private fun periodicState(
        at: String,
        interval: Int? = 30,
        taps: List<Int> = emptyList(),
        todayRecord: AttendanceRecord? = null
    ): AttendanceUiState {
        val (h, m) = at.split(':').map { it.toInt() }
        return AttendanceUiState(
            activeSlot = slot(state = SlotState.NOT_OPEN, window = window(periodicTapIntervalMinutes = interval)),
            nowSecondOfDay = h * 3600 + m * 60,
            periodicTapMinutes = taps,
            todayRecord = todayRecord
        )
    }

    @Test
    fun `a schedule with an interval asks for a tap in the period the day is in`() {
        val state = periodicState(at = "09:40")

        val period = state.currentPeriod!!
        assertEquals(5, period.index)
        assertEquals(9 * 60 + 30, period.startMinute)
        assertEquals(10 * 60, period.endMinute)
        assertEquals(16, period.count)
        assertFalse(state.isCurrentPeriodTapped)
    }

    @Test
    fun `a period that already has a tap stops asking, and the next one asks again`() {
        val tapped = periodicState(at = "09:40", taps = listOf(9 * 60 + 35))
        assertTrue(tapped.isCurrentPeriodTapped)

        val nextPeriod = periodicState(at = "10:05", taps = listOf(9 * 60 + 35))
        assertFalse(nextPeriod.isCurrentPeriodTapped)
    }

    @Test
    fun `no periodic tap is asked for outside the school hours or on a schedule without an interval`() {
        assertNull(periodicState(at = "06:40").currentPeriod)
        assertNull(periodicState(at = "15:30").currentPeriod)
        assertNull(periodicState(at = "09:40", interval = null).currentPeriod)
    }

    @Test
    fun `a declared day asks for no periodic tap`() {
        // Sakit or Dinas Luar means the reader is not on the premises to tap.
        val sick = periodicState(
            at = "09:40",
            todayRecord = record(outcome = AttendanceOutcome.SICK, statusSource = StatusSource.SELF)
        )

        assertNull(sick.currentPeriod)
    }
}

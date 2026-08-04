package com.android.feature.attendance.ui

import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceReason
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.HolidayKind
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The screen's derived predicates. These are the properties every widget on the screen branches on,
 * so a wrong one doesn't show up as a wrong pixel — it shows up as an action the user can't complete.
 *
 * The check-out cases exist because of a real dead end: the outside-zone bypass was written for the
 * check-in gate only, which left anyone on dinas luar able to check in from outside the zone and then
 * never check out. The action bar happily offered a live button, and the tap died in the ViewModel's
 * inside-zone gate with a toast.
 */
class AttendanceUiStateTest {

    private val sick = AttendanceReason(id = "1", code = "SICK", label = "Sakit", requiresEvidence = true)
    private val dinas = AttendanceReason(id = "2", code = "DINAS", label = "Dinas luar", requiresEvidence = false)

    private fun slot(
        state: SlotState = SlotState.CHECK_IN,
        photoPolicy: PhotoPolicy = PhotoPolicy.OPTIONAL
    ) = AttendanceSlot(
        slotId = "slot-1",
        code = "DAILY",
        label = "Presensi Harian",
        kind = SlotKind.DAILY,
        requiresCheckOut = true,
        requiresGeofence = true,
        photoPolicy = photoPolicy,
        window = SlotWindow(
            checkInOpenAt = "06:30",
            startAt = "07:00",
            checkInCloseAt = "07:30",
            checkOutOpenAt = "15:00",
            endAt = "15:00",
            checkOutCloseAt = "16:30"
        ),
        state = state,
        outcome = null,
        checkInAt = null,
        checkOutAt = null
    )

    private fun state(
        slotState: SlotState = SlotState.CHECK_IN,
        insideZone: Boolean = true,
        clockedIn: Boolean = false,
        clockedOut: Boolean = false,
        reason: AttendanceReason? = null,
        reasonNote: String = "",
        photoPolicy: PhotoPolicy = PhotoPolicy.OPTIONAL
    ) = AttendanceUiState(
        activeSlot = slot(state = slotState, photoPolicy = photoPolicy),
        isUserInsideZone = insideZone,
        hasClockedIn = clockedIn,
        hasClockedOut = clockedOut,
        hasEnteredClockOutPeriod = slotState == SlotState.CHECK_OUT,
        selectedReason = reason,
        reasonNote = reasonNote
    )

    // ---- the outside-zone bypass, at both gates -----------------------------

    @Test
    fun `checking in from outside the zone needs a reason`() {
        assertTrue(state(insideZone = false).requiresReason)
    }

    @Test
    fun `checking out from outside the zone needs a reason too`() {
        val leaving = state(slotState = SlotState.CHECK_OUT, insideZone = false, clockedIn = true)

        assertTrue(leaving.isCheckOutMode)
        assertTrue(leaving.requiresReason)
        // Unsatisfied until one is picked — which is what keeps the action bar pointing at the sheet
        // instead of at a punch the ViewModel would refuse.
        assertFalse(leaving.isReasonSatisfied)
    }

    @Test
    fun `a reason picked for check-out satisfies the bypass`() {
        val leaving = state(
            slotState = SlotState.CHECK_OUT,
            insideZone = false,
            clockedIn = true,
            reason = dinas
        )

        assertTrue(leaving.isReasonSatisfied)
    }

    @Test
    fun `inside the zone no reason is ever asked for`() {
        assertFalse(state(insideZone = true).requiresReason)
        assertFalse(state(slotState = SlotState.CHECK_OUT, insideZone = true, clockedIn = true).requiresReason)
        assertTrue(state(insideZone = true).isReasonSatisfied)
    }

    @Test
    fun `no reason is asked for at a gate the server is not accepting`() {
        assertFalse(state(slotState = SlotState.NOT_OPEN, insideZone = false).requiresReason)
        assertFalse(state(slotState = SlotState.CLOSED, insideZone = false).requiresReason)
    }

    @Test
    fun `a reason that demands evidence asks for the photo, not for a written note`() {
        // `requiresEvidence` is defined as "forces a photo, overriding the slot policy upward" — it
        // says nothing about text, and iOS labels the text "Catatan (opsional)". Demanding a note
        // here was this client's own rule, and it blocked the punch on a field nobody required.
        val blank = state(insideZone = false, reason = sick)

        assertTrue(blank.isReasonSatisfied)
        assertTrue(blank.isPhotoRequired)
        assertFalse(blank.isPhotoSatisfied)
    }

    @Test
    fun `outside the zone a status still has to be chosen`() {
        assertFalse(state(insideZone = false).isReasonSatisfied)
    }

    // ---- day completion -----------------------------------------------------

    @Test
    fun `a slot the server marked done is complete even without a check-out stamp`() {
        // Check-in-only slots finish this way, and the action bar and the checklist must agree about
        // it — otherwise one reports a finished day while the other still asks for a photo.
        val done = state(slotState = SlotState.DONE, clockedIn = true)

        assertTrue(done.isDayComplete)
        assertFalse(done.requiresReason)
    }

    @Test
    fun `a completed day stops asking for a reason even from outside the zone`() {
        assertFalse(state(slotState = SlotState.DONE, insideZone = false, clockedOut = true).requiresReason)
    }

    // ---- photo --------------------------------------------------------------

    @Test
    fun `a required photo is unsatisfied until one is captured`() {
        assertFalse(state(photoPolicy = PhotoPolicy.REQUIRED).isPhotoSatisfied)
        assertTrue(state(photoPolicy = PhotoPolicy.OPTIONAL).isPhotoSatisfied)
    }

    @Test
    fun `any declared status makes the photo mandatory, flag or no flag`() {
        // `dinas` carries requiresEvidence = false, and so does PERMIT ("Izin") in the server's own
        // seed — the server would take either with no evidence at all. A claim to be elsewhere is
        // exactly the claim that needs a photo, so the app asks on all of them, as iOS does. Stricter
        // than the server in the safe direction: it can only block a punch that would have been
        // accepted, never cause one to be refused.
        assertTrue(state(insideZone = false, reason = sick).isPhotoRequired)
        assertTrue(state(insideZone = false, reason = dinas).isPhotoRequired)
        // Inside the zone nothing is declared, so the slot's own policy is all that speaks.
        assertFalse(state(insideZone = true).isPhotoRequired)
    }

    // ---- the status catalogue ------------------------------------------------

    @Test
    fun `Tanpa Keterangan is not a status anyone may declare about themselves`() {
        // UNEXCUSED is the verdict for an absence nobody explained. The server publishes it anyway
        // because that row leaves allowSelfSubmit at its default of true, so the filter is the app's.
        val unexcused = AttendanceReason(id = "3", code = "UNEXCUSED", label = "Tanpa Keterangan", requiresEvidence = false)
        val withConfig = state(insideZone = false).copy(
            config = AttendanceConfig(
                serverTime = "2026-07-30T07:00:00+08:00",
                timeZone = "Asia/Makassar",
                holiday = null,
                zones = emptyList(),
                slots = emptyList(),
                reasons = listOf(sick, unexcused, dinas)
            )
        )

        assertEquals(listOf(sick, dinas), withConfig.selectableReasons)
    }

    // ---- holidays ------------------------------------------------------------

    private val independenceDay = AttendanceHoliday(
        date = "2026-08-17",
        kind = HolidayKind.NATIONAL_HOLIDAY,
        title = "Hari Kemerdekaan Republik Indonesia"
    )

    private fun holidayState(holiday: AttendanceHoliday?, slot: AttendanceSlot?) = AttendanceUiState(
        activeSlot = slot,
        config = AttendanceConfig(
            serverTime = "2026-08-17T07:00:00+08:00",
            timeZone = "Asia/Makassar",
            holiday = holiday,
            zones = emptyList(),
            slots = listOfNotNull(slot),
            reasons = emptyList()
        )
    )

    @Test
    fun `a holiday that removed the obligation replaces the punch flow`() {
        // The server drops every slot on a holiday, which the screen used to report as "Tidak ada
        // jadwal presensi untuk hari ini" — a broken assignment, not a day off.
        val closed = holidayState(independenceDay, slot = null)

        assertEquals(independenceDay, closed.holiday)
        assertTrue(closed.isHolidayWithoutObligation)
    }

    @Test
    fun `an override that kept a slot running keeps the punch flow`() {
        // "slots is empty unless an explicit attendance calendar override kept one running" — that
        // day has a real button to press, so the holiday only explains it.
        val overridden = holidayState(independenceDay, slot = slot())

        assertEquals(independenceDay, overridden.holiday)
        assertFalse(overridden.isHolidayWithoutObligation)
    }

    @Test
    fun `an ordinary day with no slot is not a holiday`() {
        // The distinction the whole fix rests on: a missing slot with no holiday behind it really is
        // an assignment problem, and must keep saying so.
        val unassigned = holidayState(holiday = null, slot = null)

        assertEquals(null, unassigned.holiday)
        assertFalse(unassigned.isHolidayWithoutObligation)
    }

    // ---- the evidence card ---------------------------------------------------

    private fun record(note: String? = null, reasonId: String? = null) = AttendanceRecord(
        id = "rec-1",
        date = "2026-07-30",
        slotId = "slot-1",
        outcome = AttendanceOutcome.PRESENT,
        reasonId = reasonId,
        checkInAt = "2026-07-30T07:05:00+08:00",
        checkOutAt = null,
        isLate = false,
        lateMinutes = 0,
        isEarlyLeave = false,
        earlyLeaveMinutes = 0,
        missingCheckIn = false,
        missingCheckOut = true,
        workMinutes = null,
        note = note
    )

    private fun withCatalogue(state: AttendanceUiState) = state.copy(
        config = AttendanceConfig(
            serverTime = "2026-07-30T07:00:00+08:00",
            timeZone = "Asia/Makassar",
            holiday = null,
            zones = emptyList(),
            slots = emptyList(),
            reasons = listOf(sick, dinas)
        )
    )

    @Test
    fun `the day's status is named through the catalogue that named it`() {
        // The record carries a reasonId and no label — the names live in config.reasons.
        val declared = withCatalogue(state(clockedIn = true)).copy(todayRecord = record(reasonId = "1"))
        assertEquals("Sakit", declared.todayReasonLabel)

        // A reason the catalogue no longer publishes must not become an id on screen.
        val stale = withCatalogue(state(clockedIn = true)).copy(todayRecord = record(reasonId = "99"))
        assertEquals(null, stale.todayReasonLabel)
    }

    @Test
    fun `a blank note is not a note`() {
        assertEquals(null, state(clockedIn = true).copy(todayRecord = record(note = "   ")).todayNote)
        assertEquals("Sakit demam", state(clockedIn = true).copy(todayRecord = record(note = "Sakit demam")).todayNote)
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
        val failed = withCatalogue(state()).onConfigFailure("Masalah koneksi internet")

        assertEquals(null, failed.configError)
        assertFalse(failed.isConfigUnavailable)
        assertEquals(SlotState.CHECK_IN, failed.activeSlot?.state)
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
}

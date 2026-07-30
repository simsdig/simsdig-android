package com.android.feature.attendance.ui

import com.android.feature.attendance.domain.model.AttendanceReason
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow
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
    fun `a reason that demands evidence is unsatisfied until the note is written`() {
        val blank = state(insideZone = false, reason = sick)
        assertFalse(blank.isReasonSatisfied)

        val written = state(insideZone = false, reason = sick, reasonNote = "Surat dokter menyusul.")
        assertTrue(written.isReasonSatisfied)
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
    fun `a reason demanding evidence makes the photo mandatory on its own`() {
        assertTrue(state(insideZone = false, reason = sick).isPhotoRequired)
        assertFalse(state(insideZone = false, reason = dinas).isPhotoRequired)
    }
}

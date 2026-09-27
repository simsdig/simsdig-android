package com.android.feature.attendance.ui

import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The day arc's geometry and wording are derived, not decided — every branch here should trace back to
 * something the server sent (a [SlotState], a [SlotWindow] time, a zone verdict). These tests exist to
 * keep it that way, and to pin the two things easiest to get subtly wrong: where a bead sits after a
 * punch, and which condition wins when several apply at once.
 */
class DayArcPresenterTest {

    private fun window(
        checkInOpenAt: String? = "06:30",
        startAt: String? = "07:00",
        checkInCloseAt: String? = "07:30",
        checkOutOpenAt: String? = "15:00",
        endAt: String? = "15:00",
        checkOutCloseAt: String? = "16:30",
        lateToleranceMinutes: Int = 0
    ) = SlotWindow(
        checkInOpenAt = checkInOpenAt,
        startAt = startAt,
        checkInCloseAt = checkInCloseAt,
        checkOutOpenAt = checkOutOpenAt,
        endAt = endAt,
        checkOutCloseAt = checkOutCloseAt,
        lateToleranceMinutes = lateToleranceMinutes
    )

    private fun slot(
        state: SlotState = SlotState.CHECK_IN,
        window: SlotWindow = window(),
        requiresCheckOut: Boolean = true,
        checkInAt: String? = null,
        checkOutAt: String? = null
    ) = AttendanceSlot(
        slotId = "slot-1",
        code = "DAILY",
        label = "Presensi Harian",
        kind = SlotKind.DAILY,
        requiresCheckOut = requiresCheckOut,
        requiresGeofence = true,
        photoPolicy = PhotoPolicy.OPTIONAL,
        window = window,
        state = state,
        outcome = null,
        checkInAt = checkInAt,
        checkOutAt = checkOutAt
    )

    /** Ready-to-punch baseline: inside the zone, location fixed, nothing done yet. */
    private fun state(
        at: String,
        slot: AttendanceSlot? = slot(),
        insideZone: Boolean = true,
        clockInTime: String? = null,
        clockOutTime: String? = null,
        role: AttendanceRole = AttendanceRole.STUDENT,
        locationState: LocationFetchState = LocationFetchState.Success,
        mockLocation: Boolean = false
    ) = AttendanceUiState(
        nowSecondOfDay = at.seconds(),
        activeSlot = slot,
        role = role,
        locationState = locationState,
        isMockLocationDetected = mockLocation,
        isUserInsideZone = insideZone,
        hasClockedIn = clockInTime != null,
        hasClockedOut = clockOutTime != null,
        clockInTime = clockInTime,
        clockOutTime = clockOutTime,
        hasEnteredClockOutPeriod = slot?.state == SlotState.CHECK_OUT,
        isWithinClockInWindow = slot?.state == SlotState.CHECK_IN,
        isWithinClockOutWindow = slot?.state == SlotState.CHECK_OUT
    )

    private fun String.seconds(): Int {
        val (h, m) = split(':').map { it.toInt() }
        return h * 3600 + m * 60
    }

    // ---- span & progress ----------------------------------------------------

    @Test
    fun `span runs from check-in opening to check-out closing`() {
        // 06:30 -> 16:30 is a 10h span; 11:30 is 5h in, so the fill sits at half.
        val arc = DayArcPresenter.derive(state(at = "11:30"))

        assertTrue(arc.hasSpan)
        assertEquals(0.5f, arc.progress, 0.001f)
    }

    @Test
    fun `progress clamps to the ends of the day instead of running past them`() {
        assertEquals(0f, DayArcPresenter.derive(state(at = "04:00")).progress, 0.001f)
        assertEquals(1f, DayArcPresenter.derive(state(at = "22:00")).progress, 0.001f)
    }

    @Test
    fun `no arc is drawn when the server sent no usable window times`() {
        val bare = slot(window = window(checkInOpenAt = null, checkOutCloseAt = null, endAt = null, checkInCloseAt = null))

        val arc = DayArcPresenter.derive(state(at = "08:00", slot = bare))

        assertFalse(arc.hasSpan)
        // The words still work — only the geometry is withheld.
        assertTrue(arc.headline.isNotBlank())
    }

    @Test
    fun `a slot with no check-out obligation shows a single gate`() {
        val arc = DayArcPresenter.derive(state(at = "08:00", slot = slot(requiresCheckOut = false)))

        assertEquals(1, arc.gates.size)
        assertEquals("masuk", arc.gates.first().label)
    }

    // ---- gates --------------------------------------------------------------

    @Test
    fun `a cleared gate sits at the time it was punched, not the time it was scheduled`() {
        // Scheduled 07:00, punched 06:30 — the bead belongs at the punch, at the very start of the span.
        val arc = DayArcPresenter.derive(
            state(at = "09:00", slot = slot(state = SlotState.CHECK_OUT), clockInTime = "06:30")
        )

        val checkIn = arc.gates.first()
        assertEquals(GateStatus.PASSED, checkIn.status)
        assertEquals("06:30", checkIn.stampedAt)
        assertEquals(0f, checkIn.position, 0.001f)
    }

    @Test
    fun `the gate the server is accepting is the active one`() {
        val arc = DayArcPresenter.derive(state(at = "07:00"))

        assertEquals(GateStatus.ACTIVE, arc.gates[0].status)
        assertEquals(GateStatus.PENDING, arc.gates[1].status)
    }

    @Test
    fun `a closed slot with no punch leaves both gates missed`() {
        val arc = DayArcPresenter.derive(state(at = "18:00", slot = slot(state = SlotState.CLOSED)))

        assertTrue(arc.gates.all { it.status == GateStatus.MISSED })
    }

    @Test
    fun `each gate carries its own window`() {
        val arc = DayArcPresenter.derive(state(at = "07:00"))

        assertEquals("06:30–07:30", arc.gates[0].window)
        assertEquals("15:00–16:30", arc.gates[1].window)
    }

    /** One word for everyone: the gate used to say "selesai" to anyone who wasn't a student. */
    @Test
    fun `the check-out gate says pulang whoever is looking`() {
        AttendanceRole.entries.forEach { role ->
            assertEquals(
                "pulang",
                DayArcPresenter.derive(state(at = "07:00", role = role)).gates[1].label
            )
        }
    }

    // ---- verdict precedence -------------------------------------------------

    @Test
    fun `a fake location outranks everything the slot state would otherwise say`() {
        val arc = DayArcPresenter.derive(state(at = "07:00", mockLocation = true))

        assertEquals(ArcTone.ERROR, arc.tone)
        assertTrue(arc.headline.contains("palsu"))
    }

    @Test
    fun `an unresolved location is reported before any gate is offered`() {
        val arc = DayArcPresenter.derive(state(at = "07:00", locationState = LocationFetchState.Fetching))

        assertEquals(ArcTone.INFO, arc.tone)
        assertTrue(arc.isLive)
        assertNull(arc.metric)
    }

    @Test
    fun `being ready to check in counts down to the window closing`() {
        // 07:00 with the window closing at 07:30 leaves half an hour.
        val arc = DayArcPresenter.derive(state(at = "07:00"))

        assertEquals(ArcTone.SUCCESS, arc.tone)
        assertEquals("Siap presensi masuk", arc.headline)
        assertEquals("30:00", arc.metric)
    }

    @Test
    fun `outside the zone reads as a warning for a student and as neutral information for staff`() {
        val student = DayArcPresenter.derive(
            state(at = "07:00", insideZone = false, role = AttendanceRole.STUDENT)
        )
        val teacher = DayArcPresenter.derive(
            state(at = "07:00", insideZone = false, role = AttendanceRole.TEACHER)
        )

        assertEquals(ArcTone.WARNING, student.tone)
        assertEquals(ArcTone.INFO, teacher.tone)
    }

    @Test
    fun `being outside the zone is reported ahead of being late`() {
        // 07:15 is past startAt, so lateness applies too — but the zone is the blocking fact.
        val arc = DayArcPresenter.derive(state(at = "07:15", insideZone = false))

        assertTrue(arc.headline.contains("luar area"))
    }

    // ---- lateness -----------------------------------------------------------

    @Test
    fun `lateness is flagged before the punch lands, measured from the start time`() {
        val arc = DayArcPresenter.derive(state(at = "07:12"))

        assertEquals(ArcTone.WARNING, arc.tone)
        assertEquals("Kamu terlambat", arc.headline)
        assertEquals("12 mnt", arc.metric)
    }

    @Test
    fun `the server's own late tolerance is honoured, not a client rule`() {
        val tolerant = slot(window = window(lateToleranceMinutes = 15))

        // 07:12 is late against startAt but still inside a 15 minute tolerance.
        val arc = DayArcPresenter.derive(state(at = "07:12", slot = tolerant))

        assertEquals("Siap presensi masuk", arc.headline)
    }

    // ---- elapsed & completion ----------------------------------------------

    @Test
    fun `once checked in the metric becomes time spent at school`() {
        val arc = DayArcPresenter.derive(
            state(at = "12:00", slot = slot(state = SlotState.CHECK_OUT), clockInTime = "06:42")
        )

        assertEquals("Siap presensi pulang", arc.headline)
        assertEquals("5j 18m", arc.metric)
        assertEquals("di sekolah", arc.metricCaption)
    }

    @Test
    fun `a finished day is settled, not live, and measures the whole stay`() {
        val arc = DayArcPresenter.derive(
            state(
                at = "16:00",
                slot = slot(state = SlotState.DONE, checkInAt = "x", checkOutAt = "x"),
                clockInTime = "06:42",
                clockOutTime = "15:03"
            )
        )

        assertFalse(arc.isLive)
        assertEquals(ArcTone.NEUTRAL, arc.tone)
        assertEquals("8j 21m", arc.metric)
    }

    @Test
    fun `a slot that has not opened yet shows when it will`() {
        val arc = DayArcPresenter.derive(state(at = "05:00", slot = slot(state = SlotState.NOT_OPEN)))

        assertEquals("Presensi belum dibuka", arc.headline)
        assertEquals("06:30", arc.metric)
        assertFalse(arc.isLive)
    }

    // ---- formatting ---------------------------------------------------------

    @Test
    fun `countdowns keep seconds under an hour and drop them above it`() {
        assertEquals("04:32", (4 * 60 + 32).asCountdownText())
        assertEquals("00:09", 9.asCountdownText())
        assertEquals("1j 5m", (3600 + 5 * 60 + 30).asCountdownText())
    }

    @Test
    fun `durations stay at minute resolution`() {
        assertEquals("45 mnt", (45 * 60 + 59).asDurationText())
        assertEquals("8j 21m", (8 * 3600 + 21 * 60).asDurationText())
    }

    @Test
    fun `leaving from outside the zone is reported, not treated as ready to punch`() {
        // The check-out gate is open and the day is measured, but the reader is outside the fence —
        // saying "Siap presensi pulang" here would promise a punch that cannot be made at all.
        val arc = DayArcPresenter.derive(
            state(
                at = "15:20",
                slot = slot(state = SlotState.CHECK_OUT),
                clockInTime = "06:42",
                insideZone = false
            )
        )

        assertEquals("Kamu di luar area sekolah", arc.headline)
        assertEquals(ArcTone.WARNING, arc.tone)
        // The stay so far is still worth showing — it's what the day already recorded.
        assertEquals("8j 38m", arc.metric)
    }

    @Test
    fun `off site at the check-out gate is a warning even for the roles that go off site routinely`() {
        // Dinas luar makes an *arrival* from outside the fence routine, and that one keeps its neutral
        // Info tone. A departure is not the same thing: a check-out has no way through from outside,
        // so being out here is a dead end rather than a normal path, and Info would understate it.
        val arc = DayArcPresenter.derive(
            state(
                at = "15:20",
                slot = slot(state = SlotState.CHECK_OUT),
                clockInTime = "06:42",
                insideZone = false,
                role = AttendanceRole.TEACHER
            )
        )

        assertEquals("Di luar area sekolah", arc.headline)
        assertEquals(ArcTone.WARNING, arc.tone)
        // The arrival gate is the one that stays neutral for the same reader in the same position.
        assertEquals(
            ArcTone.INFO,
            DayArcPresenter.derive(
                state(at = "07:00", insideZone = false, role = AttendanceRole.TEACHER)
            ).tone
        )
    }

    @Test
    fun `nothing is live when there is no span for the marker to travel`() {
        val bare = slot(window = window(checkInOpenAt = null, checkOutCloseAt = null, endAt = null, checkInCloseAt = null))

        val arc = DayArcPresenter.derive(state(at = "08:00", slot = bare))

        assertFalse(arc.hasSpan)
        assertFalse(arc.isLive)
    }

    @Test
    fun `an open check-out gate is check-out mode even without a check-in stamp`() {
        // A missed morning: the server closed the check-in gate unstamped and opened check-out. This
        // file used to derive its own `hasClockedIn && !hasClockedOut`, which called that "Belum ada
        // jadwal presensi" while the action bar — reading the shared predicate — offered a live
        // "Presensi pulang" right underneath it. Both read AttendanceUiState.isCheckOutMode now.
        val s = state(at = "15:20", slot = slot(state = SlotState.CHECK_OUT))
        val arc = DayArcPresenter.derive(s)

        assertTrue(s.isCheckOutMode)
        assertEquals("Siap presensi pulang", arc.headline)
        // No stamp to measure from, so there is no stay to report — but the gate is still offered.
        assertNull(arc.metric)
    }

    @Test
    fun `an unstamped morning reads as missed once the server opens check-out`() {
        val arc = DayArcPresenter.derive(state(at = "15:20", slot = slot(state = SlotState.CHECK_OUT)))

        val masuk = arc.gates.first { it.label == "masuk" }
        assertEquals(GateStatus.MISSED, masuk.status)
    }

    @Test
    fun `unparseable window times are rejected rather than guessed`() {
        assertNull("".toSecondOfDay())
        assertNull("25:00".toSecondOfDay())
        assertNull("07".toSecondOfDay())
        assertEquals(7 * 3600 + 30 * 60, "07:30".toSecondOfDay())
    }
}

package com.android.coreapp.ui.screen.home.components

import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow
import com.android.feature.attendance.ui.components.StatusBadgeUi
import com.android.feature.attendance.ui.components.StatusTone
import com.android.feature.jadwal.domain.model.ScheduleEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * What the Beranda "Card / Hari ini" says: the date, the stamps, the status chip, the button and
 * its helper line, and the agenda line.
 *
 * The trap the timeliness tests pin down is the zone: the window carries wall-clock times while the
 * punch is a UTC instant, so a stamp is only on time or late relative to the school's own zone —
 * judging it in the device's would call a 07:14 WITA arrival late.
 */
class TodayAttendanceCardTest {

    private val makassar = ZoneId.of("Asia/Makassar") // UTC+8

    private fun window(
        startAt: String? = "07:00",
        endAt: String? = "15:00",
        lateToleranceMinutes: Int = 0,
        earlyLeaveToleranceMinutes: Int = 0
    ) = SlotWindow(
        checkInOpenAt = "06:00",
        startAt = startAt,
        checkInCloseAt = "08:00",
        checkOutOpenAt = "14:00",
        endAt = endAt,
        checkOutCloseAt = "17:00",
        lateToleranceMinutes = lateToleranceMinutes,
        earlyLeaveToleranceMinutes = earlyLeaveToleranceMinutes
    )

    private fun slot(
        window: SlotWindow = window(),
        checkInAt: String? = null,
        checkOutAt: String? = null,
        state: SlotState = SlotState.DONE,
        outcome: AttendanceOutcome? = AttendanceOutcome.PRESENT,
        photoPolicy: PhotoPolicy = PhotoPolicy.OPTIONAL,
        requiresCheckOut: Boolean = true
    ) = AttendanceSlot(
        slotId = "slot-1",
        code = "DAILY",
        label = "Presensi Harian",
        kind = SlotKind.DAILY,
        requiresCheckOut = requiresCheckOut,
        requiresGeofence = true,
        photoPolicy = photoPolicy,
        window = window,
        state = state,
        outcome = outcome,
        checkInAt = checkInAt,
        checkOutAt = checkOutAt
    )

    @Test
    fun `no punch reads as none`() {
        assertEquals(TimeState.NONE, checkInTimeState(slot(), makassar))
        assertEquals(TimeState.NONE, checkOutTimeState(slot(), makassar))
        assertEquals(TimeState.NONE, checkInTimeState(null, makassar))
    }

    @Test
    fun `arrival before the start mark is on time`() {
        // 06:52 in Makassar.
        val state = checkInTimeState(slot(checkInAt = "2026-08-01T22:52:00.000Z"), makassar)
        assertEquals(TimeState.ON_TIME, state)
    }

    @Test
    fun `arrival past the start mark is late`() {
        // 07:20 in Makassar, no tolerance.
        val state = checkInTimeState(slot(checkInAt = "2026-08-01T23:20:00.000Z"), makassar)
        assertEquals(TimeState.LATE, state)
    }

    @Test
    fun `tolerance suppresses the flag without moving the mark`() {
        val at = "2026-08-01T23:10:00.000Z" // 07:10 in Makassar
        assertEquals(TimeState.LATE, checkInTimeState(slot(checkInAt = at), makassar))
        assertEquals(
            TimeState.ON_TIME,
            checkInTimeState(slot(window = window(lateToleranceMinutes = 15), checkInAt = at), makassar)
        )
    }

    @Test
    fun `the same instant judged in the school zone, not the device one`() {
        // 07:14 in Makassar is 06:14 in Jakarta — on time either way against a 07-00 start only
        // if the zones are respected; read as Jakarta this arrival looks 46 minutes early.
        val at = "2026-08-01T23:14:00.000Z"
        assertEquals(TimeState.LATE, checkInTimeState(slot(checkInAt = at), makassar))
        assertEquals(TimeState.ON_TIME, checkInTimeState(slot(checkInAt = at), ZoneId.of("Asia/Jakarta")))
    }

    @Test
    fun `leaving before the end is flagged, allowing for the early-leave tolerance`() {
        val at = "2026-08-02T06:50:00.000Z" // 14:50 in Makassar, end is 15:00
        assertEquals(TimeState.LATE, checkOutTimeState(slot(checkOutAt = at), makassar))
        assertEquals(
            TimeState.ON_TIME,
            checkOutTimeState(slot(window = window(earlyLeaveToleranceMinutes = 15), checkOutAt = at), makassar)
        )
    }

    @Test
    fun `leaving after the end is on time`() {
        val state = checkOutTimeState(slot(checkOutAt = "2026-08-02T07:30:00.000Z"), makassar) // 15:30
        assertEquals(TimeState.ON_TIME, state)
    }

    @Test
    fun `a window without the mark cannot judge, so it stays plain`() {
        assertEquals(
            TimeState.UNKNOWN,
            checkInTimeState(slot(window = window(startAt = null), checkInAt = "2026-08-01T23:20:00.000Z"), makassar)
        )
        assertEquals(
            TimeState.UNKNOWN,
            checkOutTimeState(slot(window = window(endAt = null), checkOutAt = "2026-08-02T06:50:00.000Z"), makassar)
        )
    }

    @Test
    fun `an unparsable stamp falls back to none, matching the dashes it renders`() {
        assertEquals(TimeState.NONE, checkInTimeState(slot(checkInAt = "not-a-date"), makassar))
    }

    @Test
    fun `an explicit offset stamp parses too`() {
        // 07:20+08:00 — the same late arrival, sent with an offset instead of Z.
        val state = checkInTimeState(slot(checkInAt = "2026-08-02T07:20:00+08:00"), makassar)
        assertEquals(TimeState.LATE, state)
    }

    // ---- Date and stamps ------------------------------------------------------------------

    @Test
    fun `the date reads as the design writes it, in Indonesian`() {
        assertEquals("Kamis, 17 September 2026", todayDateLabel(LocalDate.of(2026, 9, 17)))
        assertEquals("Senin, 5 Januari 2026", todayDateLabel(LocalDate.of(2026, 1, 5)))
    }

    @Test
    fun `a missing stamp is a dash, a stamp is the school-zone time with a dot`() {
        assertEquals("—", stampLabel(null, makassar))
        // 23:05Z is 07.05 the next morning in Makassar.
        assertEquals("07.05", stampLabel("2026-09-16T23:05:00.000Z", makassar))
        assertEquals("07.05", stampLabel("2026-09-17T07:05:00+08:00", makassar))
        assertEquals("—", stampLabel("not-a-date", makassar))
    }

    @Test
    fun `an unknown zone falls back to the device zone instead of failing`() {
        assertEquals(ZoneId.of("Asia/Makassar"), schoolZone("Asia/Makassar"))
        assertEquals(ZoneId.systemDefault(), schoolZone(null))
        assertEquals(ZoneId.systemDefault(), schoolZone("Not/AZone"))
    }

    // ---- Status chip ----------------------------------------------------------------------

    @Test
    fun `no slot today shows no chip`() {
        assertNull(dayStatus(null, makassar))
    }

    @Test
    fun `before any stamp the chip reads Belum Presensi in the neutral tone`() {
        val status = dayStatus(slot(state = SlotState.CHECK_IN, outcome = AttendanceOutcome.PENDING), makassar)
        assertEquals(StatusBadgeUi("Belum Presensi", StatusTone.NEUTRAL), status)
        // A server that sends no outcome yet reads the same while nothing is stamped.
        assertEquals(
            StatusBadgeUi("Belum Presensi", StatusTone.NEUTRAL),
            dayStatus(slot(state = SlotState.CHECK_IN, outcome = null), makassar)
        )
    }

    @Test
    fun `an on-time arrival reads Hadir in the success tone`() {
        val status = dayStatus(slot(checkInAt = "2026-08-01T22:52:00.000Z"), makassar) // 06:52
        assertEquals(StatusBadgeUi("Hadir", StatusTone.SUCCESS), status)
        // No outcome sent but a stamp on record is still a day present.
        assertEquals(
            StatusBadgeUi("Hadir", StatusTone.SUCCESS),
            dayStatus(slot(checkInAt = "2026-08-01T22:52:00.000Z", outcome = null), makassar)
        )
    }

    @Test
    fun `a late arrival or an early leave refines Hadir`() {
        assertEquals(
            StatusBadgeUi("Terlambat", StatusTone.WARNING),
            dayStatus(slot(checkInAt = "2026-08-01T23:20:00.000Z"), makassar) // 07:20
        )
        assertEquals(
            StatusBadgeUi("Pulang Cepat", StatusTone.WARNING),
            dayStatus(
                slot(checkInAt = "2026-08-01T22:52:00.000Z", checkOutAt = "2026-08-02T06:50:00.000Z"), // 14:50
                makassar
            )
        )
    }

    @Test
    fun `a declared status is shown as it is, never refined`() {
        assertEquals(
            StatusBadgeUi("Sakit", StatusTone.WARNING),
            dayStatus(slot(outcome = AttendanceOutcome.SICK, checkInAt = "2026-08-01T23:20:00.000Z"), makassar)
        )
        assertEquals(
            StatusBadgeUi("Dinas Luar", StatusTone.INFO),
            dayStatus(slot(outcome = AttendanceOutcome.OFFICIAL_DUTY), makassar)
        )
    }

    // ---- Button and helper ----------------------------------------------------------------

    @Test
    fun `with no slot the button reads the neutral Presensi and still opens the Presensi screen`() {
        // Until the config resolves, when it failed, and on a day with no slot (a holiday).
        assertEquals(TodayAction("Presensi", arrival = null, enabled = true, helper = null), todayAction(null))
    }

    @Test
    fun `an open check-in offers Presensi masuk with its window`() {
        val action = todayAction(slot(state = SlotState.CHECK_IN, outcome = AttendanceOutcome.PENDING))
        assertEquals(TodayAction("Presensi masuk", arrival = true, enabled = true, helper = "Dibuka 06.00 – 08.00"), action)
    }

    @Test
    fun `a required photo is named in the helper`() {
        val action = todayAction(
            slot(state = SlotState.CHECK_IN, outcome = AttendanceOutcome.PENDING, photoPolicy = PhotoPolicy.REQUIRED)
        )
        assertEquals("Dibuka 06.00 – 08.00 · Foto wajib", action.helper)
    }

    @Test
    fun `after check-in, before the departure window, Presensi pulang waits disabled and says when it opens`() {
        // Figma 270:4120 "Sudah presensi masuk": the departure is named, not the neutral "Presensi".
        val action = todayAction(slot(state = SlotState.CHECK_IN, checkInAt = "2026-08-01T22:52:00.000Z"))
        assertEquals(
            TodayAction("Presensi pulang", arrival = false, enabled = false, helper = "Presensi pulang dibuka 14.00 – 17.00"),
            action
        )
        // The server's NOT_OPEN reads the same.
        assertEquals(action, todayAction(slot(state = SlotState.NOT_OPEN, checkInAt = "2026-08-01T22:52:00.000Z")))
    }

    @Test
    fun `an open check-out offers Presensi pulang`() {
        val action = todayAction(slot(state = SlotState.CHECK_OUT, checkInAt = "2026-08-01T22:52:00.000Z"))
        assertEquals(TodayAction("Presensi pulang", arrival = false, enabled = true, helper = "Dibuka 14.00 – 17.00"), action)
    }

    @Test
    fun `a check-out the server offers without a check-in is still the departure gate`() {
        val action = todayAction(slot(state = SlotState.CHECK_OUT, outcome = AttendanceOutcome.PENDING))
        assertEquals("Presensi pulang", action.label)
        assertTrue(action.enabled)
    }

    @Test
    fun `a check-in that has not opened yet reads the neutral Presensi, disabled, and says when it opens`() {
        val action = todayAction(slot(state = SlotState.NOT_OPEN, outcome = AttendanceOutcome.PENDING))
        assertEquals(
            TodayAction("Presensi", arrival = null, enabled = false, helper = "Presensi masuk dibuka 06.00 – 08.00"),
            action
        )
    }

    @Test
    fun `a closed gate reads the neutral Presensi and is disabled`() {
        val action = todayAction(slot(state = SlotState.CLOSED, outcome = AttendanceOutcome.PENDING))
        assertEquals(TodayAction("Presensi", arrival = null, enabled = false, helper = "Presensi masuk sudah ditutup"), action)
    }

    // ---- Following the offline queue --------------------------------------------------------

    @Test
    fun `a queued Masuk offers Pulang once its window is open, never Masuk again`() {
        val action = todayAction(
            slot(state = SlotState.CHECK_OUT, outcome = AttendanceOutcome.PENDING),
            queuedCheckIn = true
        )
        assertEquals(TodayAction("Presensi pulang", arrival = false, enabled = true, helper = "Dibuka 14.00 – 17.00"), action)
    }

    @Test
    fun `a queued Masuk before check-out opens shows Presensi pulang disabled with when it opens`() {
        // The server has not seen the punch, so it still says CHECK_IN: the arrival is not offered
        // again, and the departure is named, disabled, with its opening time (AC3, QA step 3).
        val action = todayAction(
            slot(state = SlotState.CHECK_IN, outcome = AttendanceOutcome.PENDING),
            queuedCheckIn = true
        )
        assertEquals(
            TodayAction("Presensi pulang", arrival = false, enabled = false, helper = "Presensi pulang dibuka 14.00 – 17.00"),
            action
        )
        // Once the server says the check-in window has passed (NOT_OPEN between the two), the same.
        assertEquals(
            action,
            todayAction(slot(state = SlotState.NOT_OPEN, outcome = AttendanceOutcome.PENDING), queuedCheckIn = true)
        )
    }

    @Test
    fun `a queued Masuk never leaves the neutral label nor Masuk on the button`() {
        listOf(SlotState.CHECK_IN, SlotState.NOT_OPEN, SlotState.CHECK_OUT).forEach { state ->
            val action = todayAction(slot(state = state, outcome = AttendanceOutcome.PENDING), queuedCheckIn = true)
            assertEquals("$state", "Presensi pulang", action.label)
            assertEquals("$state", false, action.arrival)
        }
    }

    @Test
    fun `a queued Masuk with check-out not open and no window times still names Pulang`() {
        val noTimes = window().copy(checkOutOpenAt = null, checkOutCloseAt = null)
        val action = todayAction(
            slot(window = noTimes, state = SlotState.CHECK_IN, outcome = AttendanceOutcome.PENDING),
            queuedCheckIn = true
        )
        assertEquals(TodayAction("Presensi pulang", arrival = false, enabled = false, helper = null), action)
    }

    @Test
    fun `after the windows closed with a Masuk but no Pulang the button reads the neutral Presensi`() {
        val action = todayAction(slot(state = SlotState.CLOSED, checkInAt = "2026-08-01T22:52:00.000Z"))
        assertEquals(TodayAction("Presensi", arrival = null, enabled = false, helper = "Presensi pulang sudah ditutup"), action)
        assertEquals(
            action,
            todayAction(slot(state = SlotState.CLOSED, outcome = AttendanceOutcome.PENDING), queuedCheckIn = true)
        )
    }

    @Test
    fun `a queued Pulang reads Selesai while the server still offers the departure`() {
        val action = todayAction(
            slot(state = SlotState.CHECK_OUT, checkInAt = "2026-08-01T22:52:00.000Z"),
            queuedCheckOut = true
        )
        assertEquals(TodayAction("Presensi selesai", arrival = null, enabled = false, helper = null), action)
    }

    @Test
    fun `a queued Masuk on a schedule with no departure finishes the day`() {
        val action = todayAction(
            slot(state = SlotState.CHECK_IN, outcome = AttendanceOutcome.PENDING, requiresCheckOut = false),
            queuedCheckIn = true
        )
        assertEquals("Presensi selesai", action.label)
        assertFalse(action.enabled)
    }

    @Test
    fun `an empty queue leaves the server's gate as it is`() {
        val open = slot(state = SlotState.CHECK_IN, outcome = AttendanceOutcome.PENDING)
        assertEquals(todayAction(open), todayAction(open, queuedCheckIn = false, queuedCheckOut = false))
        assertEquals("Presensi masuk", todayAction(open).label)
    }

    @Test
    fun `a finished day has nothing left to press`() {
        assertEquals(
            TodayAction("Presensi selesai", arrival = null, enabled = false, helper = null),
            todayAction(slot(checkInAt = "2026-08-01T22:52:00.000Z", checkOutAt = "2026-08-02T07:30:00.000Z"))
        )
    }

    @Test
    fun `a stamped check-out finishes the day while the departure window is still open`() {
        val done = TodayAction("Presensi selesai", arrival = null, enabled = false, helper = null)
        val stamped = slot(checkInAt = "2026-08-01T22:52:00.000Z", checkOutAt = "2026-08-02T07:30:00.000Z")
        assertEquals(done, todayAction(stamped.copy(state = SlotState.CHECK_OUT)))
        assertEquals(done, todayAction(stamped.copy(state = SlotState.CLOSED)))
    }

    @Test
    fun `a schedule with no departure is finished by the arrival`() {
        val action = todayAction(
            slot(state = SlotState.CHECK_IN, checkInAt = "2026-08-01T22:52:00.000Z", requiresCheckOut = false)
        )
        assertEquals(TodayAction("Presensi selesai", arrival = null, enabled = false, helper = null), action)
    }

    @Test
    fun `a schedule with no departure still offers the arrival before it`() {
        val action = todayAction(
            slot(state = SlotState.CHECK_IN, outcome = AttendanceOutcome.PENDING, requiresCheckOut = false)
        )
        assertEquals("Presensi masuk", action.label)
        assertTrue(action.enabled)
    }

    @Test
    fun `now is the date and minute of day in the clock's zone`() {
        // 2026-08-01T23:20Z is 07:20 on 2 August in Makassar, still 1 August in UTC.
        val instant = Instant.parse("2026-08-01T23:20:00Z")
        assertEquals(LocalDate.of(2026, 8, 2) to 7 * 60 + 20, schoolNow(Clock.fixed(instant, makassar)))
        assertEquals(LocalDate.of(2026, 8, 1) to 23 * 60 + 20, schoolNow(Clock.fixed(instant, ZoneId.of("UTC"))))
    }

    @Test
    fun `a window without both ends leaves the range out rather than guessing`() {
        val noClose = window().copy(checkInCloseAt = null)
        assertNull(todayAction(slot(window = noClose, state = SlotState.CHECK_IN, outcome = AttendanceOutcome.PENDING)).helper)
    }

    // ---- Agenda ---------------------------------------------------------------------------

    private fun entry(subject: String, start: String, end: String, order: Int) = ScheduleEntry(
        id = "$order",
        dayOfWeek = 4,
        classId = "c",
        className = "X-1",
        grade = 10,
        subjectName = subject,
        subjectCode = null,
        teacherName = null,
        timeSlotName = "Jam $order",
        startTime = start,
        endTime = end,
        order = order,
        academicPeriodName = null
    )

    private val day = listOf(
        entry("Matematika", "07:00", "08:30", 1),
        entry("Rapat Guru & Tendik", "13:00", "14:30", 2)
    )

    @Test
    fun `nothing scheduled reads as no agenda`() {
        assertNull(agendaLine(emptyList(), 9 * 60))
    }

    @Test
    fun `the agenda line names the period on now`() {
        assertEquals("07.00 – 08.30 · Matematika", agendaLine(day, 7 * 60 + 15))
    }

    @Test
    fun `between periods it names the next one`() {
        assertEquals("13.00 – 14.30 · Rapat Guru & Tendik", agendaLine(day, 9 * 60 + 30))
    }

    @Test
    fun `after the last period it keeps naming the last one`() {
        assertEquals("13.00 – 14.30 · Rapat Guru & Tendik", agendaLine(day, 16 * 60))
    }

    @Test
    fun `a period without times shows its name alone`() {
        assertEquals("Upacara", agendaLine(listOf(entry("Upacara", "", "", 1)), 9 * 60))
    }
}

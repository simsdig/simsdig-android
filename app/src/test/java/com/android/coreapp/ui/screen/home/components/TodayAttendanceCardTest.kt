package com.android.coreapp.ui.screen.home.components

import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

/**
 * The Home widget's timeliness colouring. The trap these pin down is the zone: the window carries
 * wall-clock times while the punch is a UTC instant, so a stamp is only on time or late relative to
 * the school's own zone — judging it in the device's would call a 07:14 WITA arrival late.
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
        checkOutAt: String? = null
    ) = AttendanceSlot(
        slotId = "slot-1",
        code = "DAILY",
        label = "Presensi Harian",
        kind = SlotKind.DAILY,
        requiresCheckOut = true,
        requiresGeofence = true,
        photoPolicy = PhotoPolicy.OPTIONAL,
        window = window,
        state = SlotState.DONE,
        outcome = AttendanceOutcome.PRESENT,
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

    @Test
    fun `the button offers Masuk, then Pulang, then reads Selesai`() {
        assertEquals("Masuk", attendanceCtaLabel(checkedIn = false, checkedOut = false))
        assertEquals("Pulang", attendanceCtaLabel(checkedIn = true, checkedOut = false))
        assertEquals("Selesai", attendanceCtaLabel(checkedIn = true, checkedOut = true))
    }

    @Test
    fun `a Pulang without a Masuk still reads Selesai`() {
        assertEquals("Selesai", attendanceCtaLabel(checkedIn = false, checkedOut = true))
    }
}

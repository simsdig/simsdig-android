package com.android.coreapp.ui.screen.home.components

import com.android.core.common.user.model.UserType
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.attendance.domain.model.HolidayKind
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.jadwal.domain.model.ScheduleEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * What the "Agenda hari ini" row says (iOS `HomeScheduleModel.events(holiday:)`; KB SG-A-17 rules 11
 * and 12): a holiday dated today replaces the lessons, a Kegiatan is listed after them whatever the
 * day holds, and the failure line shows only when a read failed and there is nothing to list.
 */
class TodayAgendaTest {

    private val today = LocalDate.of(2026, 8, 17)
    private val nineThirty = 9 * 60 + 30

    private fun lesson(subject: String, start: String, end: String, order: Int) = ScheduleEntry(
        id = "$order",
        dayOfWeek = 1,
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

    private fun kegiatan(title: String) = CalendarEntry(
        id = title,
        kind = EntryKind.EVENT,
        title = title,
        startDate = today,
        endDate = today,
        target = null,
        hasStarted = false
    )

    private val merdeka = AttendanceHoliday(
        date = "2026-08-17",
        kind = HolidayKind.NATIONAL_HOLIDAY,
        title = "Hari Kemerdekaan RI"
    )

    private val lessons = AgendaRead(listOf(lesson("Matematika", "09:00", "10:30", 1)))
    private val noLessons = AgendaRead<ScheduleEntry>()
    private val noEvents = AgendaRead<CalendarEntry>()

    private fun agenda(
        lessons: AgendaRead<ScheduleEntry> = noLessons,
        events: AgendaRead<CalendarEntry> = noEvents,
        holiday: AttendanceHoliday? = null
    ) = todayAgenda(lessons, events, holiday, today, nineThirty)

    // ---- Kegiatan --------------------------------------------------------------------------

    @Test
    fun `a Kegiatan is listed after the timed lessons`() {
        assertEquals(
            AgendaDetail.Lines(listOf("09.00 – 10.30 · Matematika", "Kegiatan · Upacara Bendera")),
            agenda(lessons = lessons, events = AgendaRead(listOf(kegiatan("Upacara Bendera"))))
        )
    }

    @Test
    fun `a day with only a Kegiatan lists it, and several are named together`() {
        assertEquals(
            AgendaDetail.Lines(listOf("Kegiatan · Class Meeting, Pentas Seni")),
            agenda(events = AgendaRead(listOf(kegiatan("Class Meeting"), kegiatan("Pentas Seni"))))
        )
    }

    // ---- Holiday ---------------------------------------------------------------------------

    @Test
    fun `a holiday dated today replaces the lessons`() {
        assertEquals(
            AgendaDetail.Lines(listOf("Libur nasional · Hari Kemerdekaan RI")),
            agenda(lessons = lessons, holiday = merdeka)
        )
    }

    @Test
    fun `a holiday dated today is listed with today's Kegiatan, still without lessons`() {
        assertEquals(
            AgendaDetail.Lines(listOf("Libur nasional · Hari Kemerdekaan RI", "Kegiatan · Upacara Bendera")),
            agenda(lessons = lessons, events = AgendaRead(listOf(kegiatan("Upacara Bendera"))), holiday = merdeka)
        )
    }

    @Test
    fun `a holiday is still shown when the lessons read failed`() {
        assertEquals(
            AgendaDetail.Lines(listOf("Libur nasional · Hari Kemerdekaan RI")),
            agenda(lessons = AgendaRead(failed = true), holiday = merdeka)
        )
    }

    @Test
    fun `a holiday is shown while the lessons read is still running`() {
        assertEquals(
            AgendaDetail.Lines(listOf("Libur nasional · Hari Kemerdekaan RI")),
            agenda(lessons = AgendaRead(isLoading = true), holiday = merdeka)
        )
    }

    @Test
    fun `a holiday dated another day leaves the lessons alone`() {
        val yesterdays = merdeka.copy(date = "2026-08-16")
        assertEquals(
            AgendaDetail.Lines(listOf("09.00 – 10.30 · Matematika")),
            agenda(lessons = lessons, holiday = yesterdays)
        )
    }

    // ---- Failure rules ---------------------------------------------------------------------

    @Test
    fun `a failed lessons read still shows the Kegiatan, with no failure line`() {
        assertEquals(
            AgendaDetail.Lines(listOf("Kegiatan · Upacara Bendera")),
            agenda(lessons = AgendaRead(failed = true), events = AgendaRead(listOf(kegiatan("Upacara Bendera"))))
        )
    }

    @Test
    fun `a failed calendar read still shows the lessons, with no failure line`() {
        assertEquals(
            AgendaDetail.Lines(listOf("09.00 – 10.30 · Matematika")),
            agenda(lessons = lessons, events = AgendaRead(failed = true))
        )
    }

    @Test
    fun `the failure line shows when a read failed and there is nothing to list`() {
        assertEquals(AgendaDetail.Failed, agenda(lessons = AgendaRead(failed = true)))
        assertEquals(AgendaDetail.Failed, agenda(events = AgendaRead(failed = true)))
    }

    @Test
    fun `a read still running with nothing to list shows the shimmer, not the failure`() {
        assertEquals(AgendaDetail.Loading, agenda(lessons = AgendaRead(failed = true), events = AgendaRead(isLoading = true)))
    }

    @Test
    fun `both reads answering with nothing reads as no agenda`() {
        assertEquals(AgendaDetail.Empty, agenda())
    }

    // ---- Whose lessons ---------------------------------------------------------------------

    @Test
    fun `only a student's class or a teacher's own periods are listed as lessons`() {
        assertTrue(hasOwnLessons(UserType.STUDENT))
        assertTrue(hasOwnLessons(UserType.TEACHER))
        assertFalse(hasOwnLessons(UserType.STAFF))
        assertFalse(hasOwnLessons(UserType.GENERAL))
    }
}

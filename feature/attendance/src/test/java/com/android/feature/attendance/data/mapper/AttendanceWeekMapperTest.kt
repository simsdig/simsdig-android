package com.android.feature.attendance.data.mapper

import com.android.feature.attendance.data.remote.dto.AttendanceConfigDto
import com.android.feature.attendance.data.remote.dto.AttendanceConfigResponse
import com.android.feature.attendance.data.remote.dto.AttendanceHolidayDto
import com.android.feature.attendance.data.remote.dto.AttendanceScheduleDto
import com.android.feature.attendance.data.remote.dto.AttendanceSlotDto
import com.android.feature.attendance.data.remote.dto.AttendanceWeekDayDto
import com.android.feature.attendance.data.remote.dto.AttendanceWeekDto
import com.android.feature.attendance.data.remote.dto.AttendanceWeekGroupDto
import com.android.feature.attendance.data.remote.dto.AttendanceWeekResponse
import com.android.feature.attendance.domain.model.HolidayKind
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.silenceAndroidLog
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** `/me/schedule` read into the week the schedule sheet and an offline day are drawn from (SG-200). */
class AttendanceWeekMapperTest {

    @Before
    fun setUp() = silenceAndroidLog()

    @After
    fun tearDown() = unmockkAll()

    private fun schedule(
        id: String,
        checkInOpenAt: String = "06:00",
        startAt: String = "07:00",
        checkInCloseAt: String = "10:00",
        checkOutOpenAt: String? = "14:00",
        endAt: String? = "15:00",
        checkOutCloseAt: String? = "18:00",
        requiresCheckOut: Boolean? = true,
        requiresGeofence: Boolean? = true,
        photoPolicy: String? = "OPTIONAL",
        periodic: Int? = null
    ) = AttendanceScheduleDto(
        scheduleId = id,
        requiresCheckOut = requiresCheckOut,
        requiresGeofence = requiresGeofence,
        photoPolicy = photoPolicy,
        checkInOpenAt = checkInOpenAt,
        startAt = startAt,
        checkInCloseAt = checkInCloseAt,
        checkOutOpenAt = checkOutOpenAt,
        endAt = endAt,
        checkOutCloseAt = checkOutCloseAt,
        lateToleranceMinutes = 15,
        earlyLeaveToleranceMinutes = 30,
        periodicTapIntervalMinutes = periodic
    )

    /** The contract's own example: Monday with a day shift and an evening shift, the rest empty. */
    private fun twoShiftMonday() = AttendanceWeekResponse(
        success = true,
        result = AttendanceWeekDto(
            timeZone = "Asia/Makassar",
            group = AttendanceWeekGroupDto(id = "clz1grp0001", name = "Tendik"),
            week = listOf(
                AttendanceWeekDayDto(
                    dayOfWeek = 1,
                    schedules = listOf(
                        schedule("clz1sch0001"),
                        schedule(
                            "clz1sch0002",
                            checkInOpenAt = "18:00",
                            startAt = "19:00",
                            checkInCloseAt = "20:00",
                            checkOutOpenAt = "22:00",
                            endAt = "23:00",
                            checkOutCloseAt = "23:59",
                            photoPolicy = "REQUIRED"
                        )
                    )
                )
            ) + (2..7).map { AttendanceWeekDayDto(dayOfWeek = it, schedules = emptyList()) },
            holidays = listOf(AttendanceHolidayDto(date = "2026-12-25", type = "SCHOOL_HOLIDAY", title = "Hari Raya Natal"))
        )
    )

    @Test
    fun `a day with two schedules keeps both, earliest first, each with its own windows and rules`() {
        val week = AttendanceMapper.toDomain(twoShiftMonday())!!

        val monday = week.schedulesOn(DayOfWeek.MONDAY)
        assertEquals(listOf("clz1sch0001", "clz1sch0002"), monday.map { it.scheduleId })
        assertEquals("06:00", monday[0].window.checkInOpenAt)
        assertEquals("18:00", monday[0].window.checkOutCloseAt)
        assertEquals("19:00", monday[1].window.startAt)
        assertEquals("23:59", monday[1].window.checkOutCloseAt)
        assertEquals(15, monday[1].window.lateToleranceMinutes)
        assertEquals(PhotoPolicy.OPTIONAL, monday[0].photoPolicy)
        assertEquals(PhotoPolicy.REQUIRED, monday[1].photoPolicy)
        assertTrue(DayOfWeek.entries.drop(1).all { week.schedulesOn(it).isEmpty() })
    }

    @Test
    fun `the group, the zone and the holidays are read as sent`() {
        val week = AttendanceMapper.toDomain(twoShiftMonday())!!

        assertEquals("Asia/Makassar", week.timeZone)
        assertEquals("clz1grp0001", week.groupId)
        assertEquals("Tendik", week.groupName)
        val christmas = week.holidayOn(LocalDate.of(2026, 12, 25))!!
        assertEquals("Hari Raya Natal", christmas.title)
        assertEquals(HolidayKind.SCHOOL_HOLIDAY, christmas.kind)
    }

    @Test
    fun `a schedule needing no check-out, and a periodic interval, are kept`() {
        val response = AttendanceWeekResponse(
            success = true,
            result = AttendanceWeekDto(
                timeZone = "Asia/Makassar",
                group = AttendanceWeekGroupDto(id = "g", name = "Siswa"),
                week = listOf(
                    AttendanceWeekDayDto(
                        dayOfWeek = 3,
                        schedules = listOf(
                            schedule(
                                "s",
                                checkOutOpenAt = null,
                                endAt = null,
                                checkOutCloseAt = null,
                                requiresCheckOut = false,
                                periodic = 30
                            )
                        )
                    )
                ),
                holidays = emptyList()
            )
        )

        val wednesday = AttendanceMapper.toDomain(response)!!.schedulesOn(DayOfWeek.WEDNESDAY).single()

        assertFalse(wednesday.requiresCheckOut)
        assertEquals(30, wednesday.window.periodicTapIntervalMinutes)
    }

    @Test
    fun `days come back Monday first, and a day that is not 1 to 7 is dropped`() {
        val response = AttendanceWeekResponse(
            success = true,
            result = AttendanceWeekDto(
                timeZone = "Asia/Makassar",
                group = null,
                week = listOf(
                    AttendanceWeekDayDto(dayOfWeek = 7, schedules = emptyList()),
                    AttendanceWeekDayDto(dayOfWeek = 0, schedules = listOf(schedule("ghost"))),
                    AttendanceWeekDayDto(dayOfWeek = 1, schedules = emptyList())
                ),
                holidays = null
            )
        )

        val week = AttendanceMapper.toDomain(response)!!

        assertEquals(listOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY), week.days.map { it.dayOfWeek })
        assertNull(week.groupId)
        assertTrue(week.holidays.isEmpty())
    }

    @Test
    fun `an answer with no result is no week`() {
        assertNull(AttendanceMapper.toDomain(AttendanceWeekResponse(success = true, result = null)))
    }

    /** `/me/config` sends the same schedule object; one from an older server takes the slot's rules. */
    @Test
    fun `today's schedules carry their own rules, or the slot's when the server leaves them out`() {
        val config = AttendanceMapper.toDomain(
            AttendanceConfigResponse(
                success = true,
                result = AttendanceConfigDto(
                    serverTime = "2026-10-05T01:00:00Z",
                    timeZone = "Asia/Makassar",
                    slots = listOf(
                        AttendanceSlotDto(
                            slotId = "g",
                            requiresCheckOut = false,
                            photoPolicy = "REQUIRED",
                            state = "CHECK_IN",
                            schedules = listOf(
                                schedule("own", requiresCheckOut = true, photoPolicy = "OPTIONAL"),
                                schedule("inherited", requiresCheckOut = null, requiresGeofence = null, photoPolicy = null)
                            )
                        )
                    )
                )
            )
        )!!

        val (own, inherited) = config.slots.single().schedules
        assertTrue(own.requiresCheckOut)
        assertEquals(PhotoPolicy.OPTIONAL, own.photoPolicy)
        assertFalse(inherited.requiresCheckOut)
        assertEquals(PhotoPolicy.REQUIRED, inherited.photoPolicy)
    }
}

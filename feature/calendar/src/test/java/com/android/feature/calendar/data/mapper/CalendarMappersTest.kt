package com.android.feature.calendar.data.mapper

import com.android.feature.calendar.data.mapper.CalendarMappers.toCreateRequest
import com.android.feature.calendar.data.mapper.CalendarMappers.toDomain
import com.android.feature.calendar.data.mapper.CalendarMappers.toDomainList
import com.android.feature.calendar.data.mapper.CalendarMappers.toDomainOrNull
import com.android.feature.calendar.data.mapper.CalendarMappers.toGroups
import com.android.feature.calendar.data.remote.dto.CalendarEntryDto
import com.android.feature.calendar.data.remote.dto.CalendarImpactDto
import com.android.feature.calendar.data.remote.dto.CalendarTargetDto
import com.android.feature.calendar.data.remote.dto.StatusTallyDto
import com.android.feature.calendar.data.remote.dto.TargetGroupDto
import com.android.feature.calendar.domain.model.AttendanceStatus
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.StatusCount
import com.android.feature.calendar.draft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The mapper is where the contract's nullability stops; the domain past it is null-free. */
class CalendarMappersTest {

    private fun dto(
        id: String? = "e-1",
        kind: String? = "HOLIDAY",
        startDate: String? = "2026-12-21",
        endDate: String? = "2027-01-02",
        target: CalendarTargetDto? = CalendarTargetDto(allGroups = true, groups = emptyList()),
        hasStarted: Boolean? = false,
    ) = CalendarEntryDto(
        id = id,
        kind = kind,
        title = " Libur Semester Ganjil ",
        description = "",
        startDate = startDate,
        endDate = endDate,
        target = target,
        hasStarted = hasStarted,
    )

    @Test
    fun `a Libur arrives with its inclusive range, its target and a blank description as none`() {
        val entry = dto().toDomainOrNull()!!

        assertEquals(EntryKind.HOLIDAY, entry.kind)
        assertEquals("Libur Semester Ganjil", entry.title)
        assertNull(entry.description)
        assertEquals(LocalDate.of(2026, 12, 21), entry.startDate)
        assertEquals(LocalDate.of(2027, 1, 2), entry.endDate)
        assertTrue(entry.target!!.allGroups)
    }

    @Test
    fun `a Kegiatan has no target and is never started, whatever the payload says`() {
        val entry = dto(kind = "EVENT", target = CalendarTargetDto(allGroups = true), hasStarted = true).toDomainOrNull()!!

        assertNull(entry.target)
        assertFalse(entry.hasStarted)
    }

    @Test
    fun `a group target keeps its groups in the server's order`() {
        val entry = dto(
            target = CalendarTargetDto(
                allGroups = false,
                groups = listOf(TargetGroupDto("g-guru", "Guru"), null, TargetGroupDto("g-siswa", "Siswa")),
            ),
        ).toDomainOrNull()!!

        assertEquals(listOf("Guru", "Siswa"), entry.target!!.groups.map { it.name })
        assertFalse(entry.target!!.allGroups)
    }

    @Test
    fun `rows without an id, a known kind or a start date are dropped, the rest kept`() {
        val entries = listOf(
            dto(id = null),
            dto(id = "unknown-kind", kind = "NATIONAL_HOLIDAY"),
            dto(id = "no-start", startDate = null),
            dto(id = "ok"),
        ).toDomainList()

        assertEquals(listOf("ok"), entries.map { it.id })
    }

    @Test
    fun `an end before the start, or none, is read as a single day`() {
        assertEquals(LocalDate.of(2026, 12, 21), dto(endDate = "2026-12-01").toDomainOrNull()!!.endDate)
        assertEquals(LocalDate.of(2026, 12, 21), dto(endDate = null).toDomainOrNull()!!.endDate)
    }

    @Test
    fun `a full instant is read by its date part`() {
        assertEquals(LocalDate.of(2026, 12, 25), dto(startDate = "2026-12-25T00:00:00.000Z", endDate = null).toDomainOrNull()!!.startDate)
    }

    @Test
    fun `the impact keeps non-zero statuses in the server's order and skips unknown ones`() {
        val impact = CalendarImpactDto(
            touchesPastOrToday = true,
            startsToday = true,
            held = StatusTallyDto(total = 223, byStatus = mapOf("SICK" to 9, "PRESENT" to 214, "LATE" to 3, "EXCUSED" to 0)),
            released = StatusTallyDto(total = 0, byStatus = emptyMap(), absent = 0),
            requiresConfirmation = true,
        ).toDomain()

        assertEquals(
            listOf(StatusCount(AttendanceStatus.PRESENT, 214), StatusCount(AttendanceStatus.SICK, 9)),
            impact.held,
        )
        assertEquals(223, impact.heldTotal)
        assertTrue(impact.released.isEmpty())
        assertFalse(impact.liftsStartedHoliday)
    }

    @Test
    fun `released people and the Alfa among them are read from the counts`() {
        val impact = CalendarImpactDto(
            released = StatusTallyDto(total = 212, byStatus = mapOf("PRESENT" to 180, "ABSENT" to 32), absent = 32),
        ).toDomain()

        assertEquals(212, impact.releasedTotal)
        assertEquals(32, impact.releasedAbsent)
    }

    @Test
    fun `a Kegiatan is created without a target and a Libur for Semua without ids`() {
        val event = draft(kind = EntryKind.EVENT, groupIds = setOf("g-siswa")).toCreateRequest()
        val holiday = draft(allGroups = true, groupIds = setOf("g-siswa")).toCreateRequest()

        assertNull(event.target)
        assertTrue(holiday.target!!.allGroups)
        assertTrue(holiday.target!!.groupIds.isEmpty())
    }

    @Test
    fun `a blank description is not sent on create, and the title is trimmed`() {
        val request = draft(title = "  Libur Banjir ", description = "   ").toCreateRequest()

        assertEquals("Libur Banjir", request.title)
        assertNull(request.description)
    }

    @Test
    fun `a group without a name falls back to its id rather than a blank checkbox`() {
        assertEquals(listOf("g-1"), listOf(TargetGroupDto("g-1", " "), TargetGroupDto(null, "x")).toGroups().map { it.name })
    }
}

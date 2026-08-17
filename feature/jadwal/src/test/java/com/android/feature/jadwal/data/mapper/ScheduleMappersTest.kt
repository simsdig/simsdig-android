package com.android.feature.jadwal.data.mapper

import com.android.feature.jadwal.data.remote.dto.AcademicPeriodDto
import com.android.feature.jadwal.data.remote.dto.ClassDto
import com.android.feature.jadwal.data.remote.dto.ClassSubjectDto
import com.android.feature.jadwal.data.remote.dto.ScheduleDto
import com.android.feature.jadwal.data.remote.dto.ScheduleListResponse
import com.android.feature.jadwal.data.remote.dto.SubjectDto
import com.android.feature.jadwal.data.remote.dto.TeacherDto
import com.android.feature.jadwal.data.remote.dto.TimeSlotDto
import com.android.feature.jadwal.ui.util.DayOfWeekLabels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The mapper is where the timetable's nullability stops. Everything downstream — the day tabs, the
 * class filter, the rows — assumes an id, a day, a class, a subject and a slot are all present, so
 * the two jobs asserted here are that a row missing any of them is dropped rather than rendered
 * half-blank, and that `dayOfWeek` travels through untouched.
 */
class ScheduleMappersTest {

    /**
     * The day index is carried, never converted. Core validates `0..6` and reads it as
     * `date.getDay()`, so 0 is Minggu and 6 is Sabtu; a mapper that "helpfully" shifted it into
     * `java.time`'s Senin=1..Minggu=7 would move every lesson one day and still look plausible.
     */
    @Test
    fun `every day from Minggu to Sabtu reaches the domain as the same integer`() {
        val response = ScheduleListResponse(
            success = true,
            result = (0..6).map { day -> scheduleDto(id = "s$day", dayOfWeek = day) },
        )

        val entries = ScheduleMappers.toDomainList(response)

        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6), entries.map { it.dayOfWeek })
        assertEquals("Minggu", DayOfWeekLabels.label(entries.first().dayOfWeek))
        assertEquals("Sabtu", DayOfWeekLabels.label(entries.last().dayOfWeek))
    }

    /**
     * Rows arrive in whatever order the query returned them; a day's lessons have to read top to
     * bottom by slot. The sort is on the raw day, so Minggu (0) leads the list — the Senin-first
     * reading belongs to the tabs, which sort through [DayOfWeekLabels.orderIndex] instead.
     */
    @Test
    fun `entries come back ordered by day then by slot`() {
        val response = ScheduleListResponse(
            success = true,
            result = listOf(
                scheduleDto(id = "senin-2", dayOfWeek = 1, order = 2),
                scheduleDto(id = "selasa-1", dayOfWeek = 2, order = 1),
                scheduleDto(id = "senin-1", dayOfWeek = 1, order = 1),
                scheduleDto(id = "minggu-1", dayOfWeek = 0, order = 1),
            ),
        )

        assertEquals(
            listOf("minggu-1", "senin-1", "senin-2", "selasa-1"),
            ScheduleMappers.toDomainList(response).map { it.id },
        )
    }

    @Test
    fun `a full row keeps every field it was given`() {
        val response = ScheduleListResponse(
            success = true,
            result = listOf(
                ScheduleDto(
                    id = "schedule-1",
                    dayOfWeek = 3,
                    classSubject = ClassSubjectDto(
                        id = "cs-1",
                        clazz = ClassDto(id = "class-1", name = "XII IPA 1", grade = 12),
                        subject = SubjectDto(id = "subject-1", name = "Matematika", code = "MTK"),
                        teacher = TeacherDto(id = "teacher-1", name = "Sri Wahyuni"),
                    ),
                    timeSlot = TimeSlotDto(
                        id = "slot-1",
                        name = "Jam ke-2",
                        startTime = "07:45",
                        endTime = "08:30",
                        order = 2,
                    ),
                    academicPeriod = AcademicPeriodDto(id = "ap-1", name = "Ganjil 2026/2027"),
                ),
            ),
        )

        val entry = ScheduleMappers.toDomainList(response).single()

        assertEquals("schedule-1", entry.id)
        assertEquals(3, entry.dayOfWeek)
        assertEquals("class-1", entry.classId)
        assertEquals("XII IPA 1", entry.className)
        assertEquals(12, entry.grade)
        assertEquals("Matematika", entry.subjectName)
        assertEquals("MTK", entry.subjectCode)
        assertEquals("Sri Wahyuni", entry.teacherName)
        assertEquals("Jam ke-2", entry.timeSlotName)
        assertEquals("07:45", entry.startTime)
        assertEquals("08:30", entry.endTime)
        assertEquals(2, entry.order)
        assertEquals("Ganjil 2026/2027", entry.academicPeriodName)
    }

    // ---- rows that cannot be rendered ----

    /**
     * The five essentials. A row missing any of them has no honest rendering: without a day it
     * belongs to no tab, without a class it belongs to no filter, and without a slot it has neither
     * a time nor a place in the order.
     */
    @Test
    fun `a row missing an essential field is dropped rather than half-rendered`() {
        val incomplete = listOf(
            "no id" to scheduleDto(id = null),
            "no dayOfWeek" to scheduleDto(dayOfWeek = null),
            "no classSubject" to scheduleDto().copy(classSubject = null),
            "no class" to scheduleDto().copy(classSubject = ClassSubjectDto(clazz = null)),
            "no classId" to scheduleDto().copy(
                classSubject = ClassSubjectDto(
                    clazz = ClassDto(id = null, name = "XII IPA 1"),
                    subject = SubjectDto(name = "Matematika"),
                ),
            ),
            "no subject" to scheduleDto().copy(
                classSubject = ClassSubjectDto(clazz = ClassDto(id = "class-1"), subject = null),
            ),
            "no timeSlot" to scheduleDto().copy(timeSlot = null),
        )

        incomplete.forEach { (case, dto) ->
            val entries = ScheduleMappers.toDomainList(ScheduleListResponse(success = true, result = listOf(dto)))
            assertTrue("a row with $case must not reach the screen", entries.isEmpty())
        }
    }

    /** One bad row must not cost the good ones — the timetable is still worth showing without it. */
    @Test
    fun `a bad row is dropped without taking the rest of the day with it`() {
        val response = ScheduleListResponse(
            success = true,
            result = listOf(
                scheduleDto(id = "good-1", dayOfWeek = 1, order = 1),
                scheduleDto(id = null, dayOfWeek = 1, order = 2),
                scheduleDto(id = "good-2", dayOfWeek = 1, order = 3),
            ),
        )

        assertEquals(listOf("good-1", "good-2"), ScheduleMappers.toDomainList(response).map { it.id })
    }

    // ---- optional fields ----

    /**
     * Everything that is not essential has a rendering when it is missing. A blank string is
     * treated as missing too: the server sends `""` for an unnamed slot, and a row headed by an
     * empty string reads as a layout bug rather than as missing data.
     */
    @Test
    fun `blank and missing optional fields fall back to something readable`() {
        val response = ScheduleListResponse(
            success = true,
            result = listOf(
                ScheduleDto(
                    id = "schedule-1",
                    dayOfWeek = 1,
                    classSubject = ClassSubjectDto(
                        clazz = ClassDto(id = "class-1", name = "   ", grade = null),
                        subject = SubjectDto(name = "", code = "  "),
                        teacher = TeacherDto(name = " "),
                    ),
                    timeSlot = TimeSlotDto(name = "", startTime = null, endTime = null, order = null),
                    academicPeriod = AcademicPeriodDto(name = ""),
                ),
            ),
        )

        val entry = ScheduleMappers.toDomainList(response).single()

        assertEquals("(Tanpa kelas)", entry.className)
        assertEquals("(Tanpa mapel)", entry.subjectName)
        assertEquals("-", entry.timeSlotName)
        assertEquals("", entry.startTime)
        assertEquals("", entry.endTime)
        assertEquals("the slot with no order still has to sort somewhere", 0, entry.order)
        assertNull(entry.grade)
        assertNull(entry.subjectCode)
        assertNull(entry.teacherName)
        assertNull(entry.academicPeriodName)
    }

    // ---- the envelope ----

    @Test
    fun `an envelope with no result is an empty timetable, not a crash`() {
        assertEquals(
            emptyList<Any>(),
            ScheduleMappers.toDomainList(ScheduleListResponse(success = true, result = null)),
        )
        assertEquals(
            emptyList<Any>(),
            ScheduleMappers.toDomainList(ScheduleListResponse(success = true, result = emptyList())),
        )
    }

    // ---- helpers ----

    private fun scheduleDto(
        id: String? = "schedule-1",
        dayOfWeek: Int? = 1,
        classId: String = "class-1",
        className: String = "XII IPA 1",
        order: Int? = 1,
    ) = ScheduleDto(
        id = id,
        dayOfWeek = dayOfWeek,
        classSubject = ClassSubjectDto(
            id = "cs-1",
            clazz = ClassDto(id = classId, name = className, grade = 12),
            subject = SubjectDto(id = "subject-1", name = "Matematika", code = "MTK"),
            teacher = TeacherDto(id = "teacher-1", name = "Sri Wahyuni"),
        ),
        timeSlot = TimeSlotDto(id = "slot-$order", name = "Jam ke-$order", startTime = "07:00", endTime = "07:45", order = order),
        academicPeriod = AcademicPeriodDto(id = "ap-1", name = "Ganjil 2026/2027"),
    )
}

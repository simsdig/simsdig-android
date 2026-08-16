package com.android.feature.classroster.data.mapper

import com.android.feature.classroster.data.remote.dto.AvailableStudentDto
import com.android.feature.classroster.data.remote.dto.ClassDetailDto
import com.android.feature.classroster.data.remote.dto.ClassDto
import com.android.feature.classroster.data.remote.dto.HomeRoomTeacherDto
import com.android.feature.classroster.data.remote.dto.RosterStudentDto
import com.android.feature.classroster.domain.model.EnrollmentStatus
import com.android.feature.classroster.domain.model.EnrollmentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The domain models are null-free, so every absent field the server may omit has to land on a
 * default here rather than on a `!!` further up.
 */
class ClassRosterMappersTest {

    @Test
    fun `a fully populated class keeps every field`() {
        val schoolClass = ClassDto(
            id = "class-1",
            name = "X IPA 1",
            grade = 10,
            academicYear = "2026/2027",
            homeRoomTeacher = HomeRoomTeacherDto(id = "tea-1", name = "Ibu Sari"),
            studentsCount = 36,
            subjectsCount = 12,
        ).toDomain()

        assertEquals("class-1", schoolClass.id)
        assertEquals("X IPA 1", schoolClass.name)
        assertEquals(10, schoolClass.grade)
        assertEquals("2026/2027", schoolClass.academicYear)
        assertEquals("Ibu Sari", schoolClass.homeRoomTeacherName)
        assertEquals(36, schoolClass.studentsCount)
        assertEquals(12, schoolClass.subjectsCount)
    }

    @Test
    fun `an empty class row maps to blanks and zeroes rather than nulls`() {
        val schoolClass = ClassDto().toDomain()

        assertEquals("", schoolClass.id)
        assertEquals("", schoolClass.name)
        assertEquals(0, schoolClass.grade)
        assertEquals("", schoolClass.academicYear)
        assertEquals(0, schoolClass.studentsCount)
        assertEquals(0, schoolClass.subjectsCount)
    }

    /** A class with no wali kelas assigned yet is normal, so this one field stays nullable. */
    @Test
    fun `a class with no homeroom teacher keeps the name null`() {
        assertNull(ClassDto(id = "class-1").toDomain().homeRoomTeacherName)
        assertNull(ClassDto(id = "class-1", homeRoomTeacher = HomeRoomTeacherDto(id = "tea-1")).toDomain().homeRoomTeacherName)
    }

    @Test
    fun `a class detail carries its roster through`() {
        val detail = ClassDetailDto(
            id = "class-1",
            name = "X IPA 1",
            grade = 10,
            academicYear = "2026/2027",
            homeRoomTeacher = HomeRoomTeacherDto(name = "Ibu Sari"),
            students = listOf(RosterStudentDto(id = "s1"), RosterStudentDto(id = "s2")),
        ).toDomain()

        assertEquals("Ibu Sari", detail.homeRoomTeacherName)
        assertEquals(listOf("s1", "s2"), detail.students.map { it.id })
    }

    @Test
    fun `a class detail with no students is an empty roster, not a null one`() {
        assertEquals(emptyList<Any>(), ClassDetailDto(id = "class-1").toDomain().students)
    }

    @Test
    fun `a roster student keeps its enrolment fields`() {
        val student = RosterStudentDto(
            id = "s1",
            name = "Budi",
            nisn = "0051234567",
            nipd = "1234",
            enrollmentType = "TRANSFER",
            enrollmentStatus = "COMPLETED",
        ).toDomain()

        assertEquals("Budi", student.name)
        assertEquals("0051234567", student.nisn)
        assertEquals("1234", student.nipd)
        assertEquals(EnrollmentType.TRANSFER, student.enrollmentType)
        assertEquals(EnrollmentStatus.COMPLETED, student.enrollmentStatus)
    }

    /**
     * A value the app has never heard of must render as UNKNOWN rather than crash the roster: Core
     * can add an enrolment kind without every installed build being replaced first.
     */
    @Test
    fun `an unrecognised or missing enrolment value falls back to UNKNOWN`() {
        val unknown = RosterStudentDto(id = "s1", enrollmentType = "EXCHANGE", enrollmentStatus = "SUSPENDED").toDomain()
        assertEquals(EnrollmentType.UNKNOWN, unknown.enrollmentType)
        assertEquals(EnrollmentStatus.UNKNOWN, unknown.enrollmentStatus)

        val missing = RosterStudentDto(id = "s2").toDomain()
        assertEquals(EnrollmentType.UNKNOWN, missing.enrollmentType)
        assertEquals(EnrollmentStatus.UNKNOWN, missing.enrollmentStatus)
        assertEquals("", missing.name)
        assertEquals("", missing.nisn)
        assertEquals("", missing.nipd)
    }

    @Test
    fun `every enrolment name Core sends is recognised`() {
        EnrollmentType.entries.forEach { expected ->
            assertEquals(expected, RosterStudentDto(enrollmentType = expected.name).toDomain().enrollmentType)
        }
        EnrollmentStatus.entries.forEach { expected ->
            assertEquals(expected, RosterStudentDto(enrollmentStatus = expected.name).toDomain().enrollmentStatus)
        }
    }

    @Test
    fun `an available student with nothing but an id still maps`() {
        val student = AvailableStudentDto(id = "a1").toDomain()

        assertEquals("a1", student.id)
        assertEquals("", student.name)
        assertEquals("", student.nisn)
        assertEquals("", student.nipd)
    }

    @Test
    fun `a populated available student keeps the fields the sheet searches on`() {
        val student = AvailableStudentDto(id = "a1", name = "Budi", nisn = "0051234567", nipd = "1234").toDomain()

        assertEquals("Budi", student.name)
        assertEquals("0051234567", student.nisn)
        assertEquals("1234", student.nipd)
    }
}

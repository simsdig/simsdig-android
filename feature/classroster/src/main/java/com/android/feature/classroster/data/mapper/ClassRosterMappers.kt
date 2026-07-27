package com.android.feature.classroster.data.mapper

import com.android.feature.classroster.data.remote.dto.AvailableStudentDto
import com.android.feature.classroster.data.remote.dto.ClassDetailDto
import com.android.feature.classroster.data.remote.dto.ClassDto
import com.android.feature.classroster.data.remote.dto.RosterStudentDto
import com.android.feature.classroster.domain.model.AvailableStudent
import com.android.feature.classroster.domain.model.ClassDetail
import com.android.feature.classroster.domain.model.EnrollmentStatus
import com.android.feature.classroster.domain.model.EnrollmentType
import com.android.feature.classroster.domain.model.RosterStudent
import com.android.feature.classroster.domain.model.SchoolClass

/** DTO -> domain mappers for the class-roster endpoints. All nullability absorbed here. */

fun ClassDto.toDomain(): SchoolClass = SchoolClass(
    id = id.orEmpty(),
    name = name.orEmpty(),
    grade = grade ?: 0,
    academicYear = academicYear.orEmpty(),
    homeRoomTeacherName = homeRoomTeacher?.name,
    studentsCount = studentsCount ?: 0,
    subjectsCount = subjectsCount ?: 0,
)

fun ClassDetailDto.toDomain(): ClassDetail = ClassDetail(
    id = id.orEmpty(),
    name = name.orEmpty(),
    grade = grade ?: 0,
    academicYear = academicYear.orEmpty(),
    homeRoomTeacherName = homeRoomTeacher?.name,
    students = students?.map { it.toDomain() }.orEmpty(),
)

fun RosterStudentDto.toDomain(): RosterStudent = RosterStudent(
    id = id.orEmpty(),
    name = name.orEmpty(),
    nisn = nisn.orEmpty(),
    nipd = nipd.orEmpty(),
    enrollmentType = enrollmentType.toEnrollmentType(),
    enrollmentStatus = enrollmentStatus.toEnrollmentStatus(),
)

fun AvailableStudentDto.toDomain(): AvailableStudent = AvailableStudent(
    id = id.orEmpty(),
    name = name.orEmpty(),
    nisn = nisn.orEmpty(),
    nipd = nipd.orEmpty(),
)

private fun String?.toEnrollmentType(): EnrollmentType =
    this?.let { runCatching { EnrollmentType.valueOf(it) }.getOrNull() } ?: EnrollmentType.UNKNOWN

private fun String?.toEnrollmentStatus(): EnrollmentStatus =
    this?.let { runCatching { EnrollmentStatus.valueOf(it) }.getOrNull() } ?: EnrollmentStatus.UNKNOWN

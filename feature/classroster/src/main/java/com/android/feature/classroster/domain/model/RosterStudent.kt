package com.android.feature.classroster.domain.model

enum class EnrollmentType { PROMOTED, NEW_STUDENT, TRANSFER, REPEATED, UNKNOWN }

enum class EnrollmentStatus { ACTIVE, COMPLETED, UNKNOWN }

data class RosterStudent(
    val id: String,
    val name: String,
    val nisn: String,
    val nipd: String,
    val enrollmentType: EnrollmentType,
    val enrollmentStatus: EnrollmentStatus,
)

data class ClassDetail(
    val id: String,
    val name: String,
    val grade: Int,
    val academicYear: String,
    val homeRoomTeacherName: String?,
    val students: List<RosterStudent>,
)

data class AvailableStudent(
    val id: String,
    val name: String,
    val nisn: String,
    val nipd: String,
)

/** [studentStatus] mirrors the backend's post-unassign enrollment status; `null` keeps it ACTIVE. */
enum class UnassignStudentStatus { TRANSFERRED, DROPPED_OUT }

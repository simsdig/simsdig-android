package com.android.feature.classroster.domain.model

data class SchoolClass(
    val id: String,
    val name: String,
    val grade: Int,
    val academicYear: String,
    val homeRoomTeacherName: String?,
    val studentsCount: Int,
    val subjectsCount: Int,
)

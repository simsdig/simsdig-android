package com.android.feature.lms.domain.model

data class Course(
    val id: String,
    val name: String,
    val subject: String,
    val className: String,
    val teacherName: String,
    val teacherImage: String = "",
    val materialCount: Int,
    val assignmentCount: Int,
    val grade: Int = 0,
    val coverImage: String = "",
    val status: String = "",
    val academicYear: String = "",
    val progressCompleted: Int = 0,
    val progressTotal: Int = 0,     // 0 = no progress data
)

// Progress comes from the server's `myProgress` on both screens, so list and detail cannot disagree.
data class CourseDetail(
    val id: String,
    val name: String,
    val subject: String,
    val className: String,
    val teacherName: String,
    val teacherImage: String = "",
    val description: String,
    val studentCount: Int = 0,
    val coverImage: String = "",
    val status: String = "",
    val academicYear: String = "",
    val progressCompleted: Int = 0,
    val progressTotal: Int = 0,     // 0 = no progress data
)

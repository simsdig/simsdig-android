package com.android.feature.lms.domain.model

data class TeacherCourse(
    val id: String,
    val title: String,
    val subjectName: String,
    val subjectCode: String,
    val className: String,       // rombel, e.g. "XII IPA 1"
    val grade: Int = 0,
    val academicYear: String = "",
    val status: String = "",     // lifecycle status, e.g. "ACTIVE"
    val coverImage: String = "", // resolved banner URL; blank -> branded default cover
    val ownerName: String,
    val ownerImage: String = "",
    val isOwned: Boolean = false,
    val isCoTeacher: Boolean = false,
    val counts: TeacherCourseCounts = TeacherCourseCounts(),
)

data class TeacherCourseCounts(
    val students: Int = 0,
    val materials: Int = 0,
    val quizzes: Int = 0,
    val assignments: Int = 0,
)

data class TeacherCourseDetail(
    val course: TeacherCourse,
    val description: String = "",
    val teachers: List<CourseTeacher> = emptyList(),
    val archivedAt: String? = null,
    val requestNote: String? = null,
    val rejectionReason: String? = null,
    val reviewedAt: String? = null,
)

data class CourseTeacher(
    val teacherId: String,
    val name: String,
    val email: String = "",
    val image: String = "",
    val isOwner: Boolean = false,
    val addedAt: String? = null,
)

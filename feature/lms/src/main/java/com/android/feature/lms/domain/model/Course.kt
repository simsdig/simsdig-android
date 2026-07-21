package com.android.feature.lms.domain.model

/** A course (LMS "Kelas Pembelajaran") the student is enrolled in. List-item shape. */
data class Course(
    val id: String,
    val name: String,
    val subject: String,
    val className: String,      // rombel, e.g. "XII IPA 1"
    val teacherName: String,
    val teacherImage: String = "", // resolved owner.image URL; blank -> initials/icon fallback
    val materialCount: Int,
    val assignmentCount: Int,
    val grade: Int = 0,           // tingkat (10/11/12); 0 = unknown/hidden
    val coverImage: String = "",  // resolved banner URL; blank -> branded default cover
    val status: String = "",      // lifecycle status, e.g. "ACTIVE"
    val academicYear: String = "", // e.g. "2024/2025"
    val progressCompleted: Int = 0, // student's completed classwork (myProgress)
    val progressTotal: Int = 0,     // student's total classwork; 0 = no progress data
)

/**
 * Course header for the detail hub.
 *
 * Progress comes from the server's `myProgress` (all classwork), not from counting completed
 * materials — the list card uses the same source, so the two screens can't disagree about the same
 * class.
 */
data class CourseDetail(
    val id: String,
    val name: String,
    val subject: String,
    val className: String,
    val teacherName: String,
    val teacherImage: String = "",  // resolved owner.image URL; blank -> initials fallback
    val description: String,
    val studentCount: Int = 0,      // counts.students; 0 = unknown/hidden
    val quizCount: Int? = null,     // counts.quizzes; null = API didn't send it, not just zero
    val coverImage: String = "",    // resolved banner URL; blank -> branded default cover
    val status: String = "",        // lifecycle status, e.g. "ACTIVE"
    val academicYear: String = "",  // e.g. "2024/2025"
    val progressCompleted: Int = 0,
    val progressTotal: Int = 0,     // 0 = no progress data
)

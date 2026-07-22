package com.android.feature.lms.domain.model

/**
 * Aggregated client-side from the teacher's course list `counts` — no dedicated overview endpoint is
 * used (GET /courses/overview/stats requires manage:course, which is admin-only).
 */
data class TeacherDashboard(
    val totalClasses: Int = 0,
    val totalStudents: Int = 0,
    val totalMaterials: Int = 0,
    val totalAssignments: Int = 0,
    val totalQuizzes: Int = 0,
    val perClass: List<TeacherCourse> = emptyList(),
)

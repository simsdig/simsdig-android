package com.android.feature.lms.domain.model

/** Minimal student identity, shared by the Progres and Nilai tabs. */
data class MemberRef(
    val id: String,
    val name: String,
    val nisn: String = "",
    val imageUrl: String = "",
)

data class ProgressTotals(
    val materials: Int = 0,
    val quizzes: Int = 0,
    val assignments: Int = 0,
)

data class StudentProgress(
    val student: MemberRef,
    val materialsCompleted: Int = 0,
    val quizzesCompleted: Int = 0,
    val assignmentsSubmitted: Int = 0,
    val progress: Int = 0, // 0..100, server-computed
)

/** GET /courses/{id}/progress result. Named "Report" to avoid clashing with the student progress-bar composable. */
data class CourseProgressReport(
    val totals: ProgressTotals = ProgressTotals(),
    val rows: List<StudentProgress> = emptyList(),
)

package com.android.feature.violation.navigation

object ViolationRoutes {

    const val ARG_VIOLATION_ID = "violationId"
    const val ARG_STUDENT_ID = "studentId"

    const val LIST = "violation_list"
    const val CREATE = "violation_create"

    const val DETAIL = "violation_detail/{$ARG_VIOLATION_ID}"

    fun detail(violationId: String) = "violation_detail/$violationId"

    /** `manage:violation` only; the Pelanggaran list offers the way in to no one else. */
    const val POINTS = "violation_points"
    const val STUDENT = "violation_points/{$ARG_STUDENT_ID}"

    fun student(studentId: String) = "violation_points/$studentId"
}

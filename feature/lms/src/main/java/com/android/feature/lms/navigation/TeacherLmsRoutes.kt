package com.android.feature.lms.navigation

/**
 * Public navigation surface for the teacher LMS destinations. Mirrors [LmsRoutes]: the teacher course
 * list is the bottom-tab root (branched from inside :feature:lms, see [LmsKelasTabRoute]); only the
 * drill-down destinations live on the outer graph.
 */
object TeacherLmsRoutes {
    const val ARG_COURSE_ID = "courseId"

    const val TEACHER_DASHBOARD = "lms/teacher/dashboard"
    const val TEACHER_COURSE_DETAIL = "lms/teacher/course/{$ARG_COURSE_ID}"
    const val TEACHER_COURSE_SETTINGS = "lms/teacher/course/{$ARG_COURSE_ID}/settings"

    fun teacherCourseDetail(courseId: String) = "lms/teacher/course/$courseId"
    fun teacherCourseSettings(courseId: String) = "lms/teacher/course/$courseId/settings"

    /**
     * [androidx.navigation.NavBackStackEntry.savedStateHandle] key the settings screen sets (on its
     * *previous* — i.e. the course detail screen's — entry) right after a description/cover save or an
     * archive/restore toggle, so the detail screen knows to reload its header instead of trusting the
     * stale snapshot it already has in memory.
     */
    const val RESULT_COURSE_CHANGED = "teacherCourse_changed"
}

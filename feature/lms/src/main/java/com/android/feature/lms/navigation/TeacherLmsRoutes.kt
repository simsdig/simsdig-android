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

    fun teacherCourseDetail(courseId: String) = "lms/teacher/course/$courseId"
}

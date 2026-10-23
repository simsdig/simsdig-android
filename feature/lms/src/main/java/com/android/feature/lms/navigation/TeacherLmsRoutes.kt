package com.android.feature.lms.navigation

object TeacherLmsRoutes {
    const val ARG_COURSE_ID = "courseId"

    const val TEACHER_DASHBOARD = "lms/teacher/dashboard"
    const val TEACHER_COURSE_DETAIL = "lms/teacher/course/{$ARG_COURSE_ID}"
    const val TEACHER_COURSE_SETTINGS = "lms/teacher/course/{$ARG_COURSE_ID}/settings"

    fun teacherCourseDetail(courseId: String) = "lms/teacher/course/$courseId"
    fun teacherCourseSettings(courseId: String) = "lms/teacher/course/$courseId/settings"

    // savedStateHandle key set on the previous (course detail) entry after a settings save, so it reloads.
    const val RESULT_COURSE_CHANGED = "teacherCourse_changed"
}

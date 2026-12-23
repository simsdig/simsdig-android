package com.android.feature.lms.navigation

object LmsRoutes {
    const val ARG_COURSE_ID = "courseId"
    const val ARG_MATERIAL_ID = "materialId"
    const val ARG_ASSIGNMENT_ID = "assignmentId"
    const val ARG_QUIZ_ID = "quizId"
    const val ARG_ATTEMPT_ID = "attemptId"

    const val COURSE_DETAIL = "lms/course/{$ARG_COURSE_ID}"
    // Carries courseId too: material detail is read from the course materials list.
    const val MATERIAL_DETAIL = "lms/material/{$ARG_COURSE_ID}/{$ARG_MATERIAL_ID}"
    const val ASSIGNMENT_DETAIL = "lms/assignment/{$ARG_ASSIGNMENT_ID}"
    const val QUIZ_DETAIL = "lms/quiz/{$ARG_QUIZ_ID}"
    // A start only: the server has not made the attempt yet, so there is no id.
    const val QUIZ_ATTEMPT = "lms/quiz/{$ARG_QUIZ_ID}/attempt"
    // An attempt that exists. A live one is continued, any other shows its result.
    const val QUIZ_ATTEMPT_BY_ID = "lms/quiz-attempt/{$ARG_ATTEMPT_ID}"

    // Set on the previous entry when classwork turns out unavailable (SG-353): the list that opened it
    // still shows it, so the course detail rereads its lists on return.
    const val RESULT_CLASSWORK_CHANGED = "lms_classwork_changed"

    fun courseDetail(courseId: String) = "lms/course/$courseId"
    fun materialDetail(courseId: String, materialId: String) = "lms/material/$courseId/$materialId"
    fun assignmentDetail(assignmentId: String) = "lms/assignment/$assignmentId"
    fun quizDetail(quizId: String) = "lms/quiz/$quizId"
    fun quizAttempt(quizId: String) = "lms/quiz/$quizId/attempt"
    fun quizAttemptById(attemptId: String) = "lms/quiz-attempt/$attemptId"
}

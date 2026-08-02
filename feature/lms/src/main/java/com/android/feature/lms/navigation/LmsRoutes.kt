package com.android.feature.lms.navigation

/**
 * Public navigation surface of the LMS feature. :app consumes these constants + [lmsNavGraph] to
 * register the full-screen LMS destinations on its outer NavHost, without referencing any internal
 * screen/ViewModel.
 *
 * The courses list is the bottom-tab root and stays on :app's `Screen.Kelas` ("kelas") route inside
 * the nested tab NavHost; only the drill-down destinations below live on the outer graph.
 */
object LmsRoutes {
    const val ARG_COURSE_ID = "courseId"
    const val ARG_MATERIAL_ID = "materialId"
    const val ARG_ASSIGNMENT_ID = "assignmentId"
    const val ARG_QUIZ_ID = "quizId"
    const val ARG_ATTEMPT_ID = "attemptId"

    const val COURSE_DETAIL = "lms/course/{$ARG_COURSE_ID}"
    // Material detail is sourced from the course materials list (no single-material GET exists on the
    // backend), so the route carries courseId alongside materialId.
    const val MATERIAL_DETAIL = "lms/material/{$ARG_COURSE_ID}/{$ARG_MATERIAL_ID}"
    const val ASSIGNMENT_DETAIL = "lms/assignment/{$ARG_ASSIGNMENT_ID}"
    const val QUIZ_DETAIL = "lms/quiz/{$ARG_QUIZ_ID}"
    // Taking is keyed by the quiz, not by an attempt: which attempt it lands on (a resumed one or a
    // brand-new one) is the server's call, so the client has no id to route with until it answers.
    const val QUIZ_ATTEMPT = "lms/quiz/{$ARG_QUIZ_ID}/attempt"
    // Reviewing a finished attempt, on the other hand, names exactly one.
    const val QUIZ_ATTEMPT_RESULT = "lms/quiz-attempt/{$ARG_ATTEMPT_ID}"

    fun courseDetail(courseId: String) = "lms/course/$courseId"
    fun materialDetail(courseId: String, materialId: String) = "lms/material/$courseId/$materialId"
    fun assignmentDetail(assignmentId: String) = "lms/assignment/$assignmentId"
    fun quizDetail(quizId: String) = "lms/quiz/$quizId"
    fun quizAttempt(quizId: String) = "lms/quiz/$quizId/attempt"
    fun quizAttemptResult(attemptId: String) = "lms/quiz-attempt/$attemptId"
}

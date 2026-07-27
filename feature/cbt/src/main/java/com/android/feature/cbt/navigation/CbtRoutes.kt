package com.android.feature.cbt.navigation

object CbtRoutes {
    const val EXAM_LIST = "cbt/exam/list"

    const val EXAM_START = "cbt/exam/{examId}/start"
    fun examStart(examId: String) = "cbt/exam/$examId/start"

    const val EXAM_RESULT = "cbt/exam/{examId}/result"
    fun examResult(examId: String) = "cbt/exam/$examId/result"
}

package com.android.feature.cbt.navigation

import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDisplayStatus

object CbtRoutes {
    const val EXAM_LIST = "cbt/exam/list"

    // displayStatus/attemptStatus are carried over from the exam list (already known there) so the
    // detail screen never has to re-derive them; attemptStatus is "NONE" when the student has no attempt.
    const val EXAM_DETAIL = "cbt/exam/{examId}/detail?displayStatus={displayStatus}&attemptStatus={attemptStatus}"
    fun examDetail(examId: String, displayStatus: ExamDisplayStatus, attemptStatus: ExamAttemptStatus?) =
        "cbt/exam/$examId/detail?displayStatus=${displayStatus.name}&attemptStatus=${attemptStatus?.name ?: "NONE"}"

    // Passcode entry, only reached when the detail screen reports `requiresPasscode = true`.
    const val EXAM_START = "cbt/exam/{examId}/start"
    fun examStart(examId: String) = "cbt/exam/$examId/start"

    // attemptId is always already known by the caller (both start() and resume() return it from
    // POST /exams/{examId}/attempts), so it's carried here instead of the runner re-fetching it via
    // GET /exams/{examId}/attempts just to look up its own attempt.
    const val EXAM_RUNNER = "cbt/exam/{examId}/runner/{attemptId}"
    fun examRunner(examId: String, attemptId: String) = "cbt/exam/$examId/runner/$attemptId"

    const val EXAM_RESULT = "cbt/exam/{examId}/result"
    fun examResult(examId: String) = "cbt/exam/$examId/result"
}

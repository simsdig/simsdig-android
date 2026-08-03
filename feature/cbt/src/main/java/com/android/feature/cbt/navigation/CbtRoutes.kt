package com.android.feature.cbt.navigation

import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDisplayStatus

object CbtRoutes {
    const val EXAM_LIST = "cbt/exam/list"

    // displayStatus/attemptStatus/attemptId are carried over from the exam list (already known there)
    // so the detail screen never has to re-derive them; attemptStatus is "NONE" and attemptId is
    // blank when the student has no attempt yet. attemptId only exists to hand off to the result
    // route's VIEW_RESULT action (AND-54) — the detail screen itself never calls an attempt endpoint.
    const val EXAM_DETAIL =
        "cbt/exam/{examId}/detail?displayStatus={displayStatus}&attemptStatus={attemptStatus}&attemptId={attemptId}"
    fun examDetail(examId: String, displayStatus: ExamDisplayStatus, attemptStatus: ExamAttemptStatus?, attemptId: String?) =
        "cbt/exam/$examId/detail?displayStatus=${displayStatus.name}" +
            "&attemptStatus=${attemptStatus?.name ?: "NONE"}&attemptId=${attemptId.orEmpty()}"

    // Passcode entry, only reached when the detail screen reports `requiresPasscode = true`.
    // requireLocation (AND-53) and enforceIntegrity (AND-64) are both carried over from the detail
    // screen's already-loaded ExamDetail, so the passcode screen never has to re-fetch the exam
    // just to know whether to gate on location or refuse an untrustworthy device.
    const val EXAM_START =
        "cbt/exam/{examId}/start?requireLocation={requireLocation}&enforceIntegrity={enforceIntegrity}"
    fun examStart(examId: String, requireLocation: Boolean, enforceIntegrity: Boolean) =
        "cbt/exam/$examId/start?requireLocation=$requireLocation&enforceIntegrity=$enforceIntegrity"

    // attemptId is always already known by the caller (both start() and resume() return it from
    // POST /exams/{examId}/attempts), so it's carried here instead of the runner re-fetching it via
    // GET /exams/{examId}/attempts just to look up its own attempt.
    const val EXAM_RUNNER = "cbt/exam/{examId}/runner/{attemptId}"
    fun examRunner(examId: String, attemptId: String) = "cbt/exam/$examId/runner/$attemptId"

    // locked distinguishes an integrity lockout (AND-51) from a normal finish, so the result screen
    // (AND-54) can show the right state before its own attempt fetch confirms it either way.
    const val EXAM_RESULT = "cbt/exam/{examId}/result/{attemptId}?locked={locked}"
    fun examResult(examId: String, attemptId: String, locked: Boolean = false) =
        "cbt/exam/$examId/result/$attemptId?locked=$locked"
}

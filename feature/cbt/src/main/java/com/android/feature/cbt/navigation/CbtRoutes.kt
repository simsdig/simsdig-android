package com.android.feature.cbt.navigation

import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDisplayStatus

object CbtRoutes {
    const val EXAM_LIST = "cbt/exam/list"

    const val EXAM_DETAIL =
        "cbt/exam/{examId}/detail?displayStatus={displayStatus}&attemptStatus={attemptStatus}&attemptId={attemptId}"
    fun examDetail(examId: String, displayStatus: ExamDisplayStatus, attemptStatus: ExamAttemptStatus?, attemptId: String?) =
        "cbt/exam/$examId/detail?displayStatus=${displayStatus.name}" +
            "&attemptStatus=${attemptStatus?.name ?: "NONE"}&attemptId=${attemptId.orEmpty()}"

    const val EXAM_START =
        "cbt/exam/{examId}/start?requireLocation={requireLocation}&enforceIntegrity={enforceIntegrity}&resume={resume}"
    fun examStart(examId: String, requireLocation: Boolean, enforceIntegrity: Boolean, resume: Boolean) =
        "cbt/exam/$examId/start?requireLocation=$requireLocation&enforceIntegrity=$enforceIntegrity&resume=$resume"

    const val EXAM_RUNNER = "cbt/exam/{examId}/runner/{attemptId}"
    fun examRunner(examId: String, attemptId: String) = "cbt/exam/$examId/runner/$attemptId"

    const val EXAM_PROOF = "cbt/exam/{examId}/proof/{attemptId}?fromDetail={fromDetail}"
    fun examProof(examId: String, attemptId: String, fromDetail: Boolean = false) =
        "cbt/exam/$examId/proof/$attemptId?fromDetail=$fromDetail"

    const val EXAM_RESULT = "cbt/exam/{examId}/result/{attemptId}?locked={locked}"
    fun examResult(examId: String, attemptId: String, locked: Boolean = false) =
        "cbt/exam/$examId/result/$attemptId?locked=$locked"
}

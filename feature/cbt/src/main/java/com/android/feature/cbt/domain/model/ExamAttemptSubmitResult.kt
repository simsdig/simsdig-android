package com.android.feature.cbt.domain.model

/** Result of `POST /exam-attempts/{attemptId}/submit` — enough to route to the result screen. */
data class ExamAttemptSubmitResult(
    val attemptId: String,
    val status: ExamAttemptStatus,
)

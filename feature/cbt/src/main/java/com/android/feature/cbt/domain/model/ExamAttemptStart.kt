package com.android.feature.cbt.domain.model

import java.time.LocalDateTime

data class ExamAttemptStart(
    val attemptId: String,
    val examId: String,
    val status: ExamAttemptStatus,
    val startedAt: LocalDateTime?,
    val deadline: LocalDateTime?,
)

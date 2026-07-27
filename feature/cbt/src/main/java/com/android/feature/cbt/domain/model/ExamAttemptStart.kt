package com.android.feature.cbt.domain.model

import java.time.LocalDateTime

/** Result of `POST /exams/{examId}/attempts` — the attempt just started or resumed on this device. */
data class ExamAttemptStart(
    val attemptId: String,
    val examId: String,
    val status: ExamAttemptStatus,
    val startedAt: LocalDateTime?,
    /** Counts down to this; null means unscheduled (no time limit). */
    val deadline: LocalDateTime?,
)

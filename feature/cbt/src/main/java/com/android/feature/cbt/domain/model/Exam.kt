package com.android.feature.cbt.domain.model

import java.time.LocalDateTime

enum class ExamDisplayStatus {
    NOT_STARTED,
    SCHEDULED,
    ONGOING,
    FINISHED,
}

enum class ExamAttemptStatus {
    IN_PROGRESS,
    SUBMITTED,
    GRADED,
    LOCKED,
}

data class ExamAttemptSummary(
    val id: String,
    val status: ExamAttemptStatus,
    val submittedAt: LocalDateTime?,
    val totalScore: Int?,
)

data class Exam(
    val id: String,
    val title: String,
    val subjectName: String,
    val ownerName: String,
    val displayStatus: ExamDisplayStatus,
    val isScheduled: Boolean,
    val openAt: LocalDateTime?,
    val dueAt: LocalDateTime?,
    val durationMinutes: Int?,
    val questionCount: Int,
    val showResults: Boolean,
    val attempt: ExamAttemptSummary?,
)

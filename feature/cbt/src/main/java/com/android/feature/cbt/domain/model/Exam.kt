package com.android.feature.cbt.domain.model

import java.time.LocalDateTime

/** Mirrors the backend's computed `displayStatus` (`exam.displayStatus`, see CR-422). */
enum class ExamDisplayStatus {
    NOT_STARTED,
    SCHEDULED,
    ONGOING,
    FINISHED,
}

/** Mirrors the backend's `ExamAttempt.status` enum. */
enum class ExamAttemptStatus {
    IN_PROGRESS,
    SUBMITTED,
    GRADED,
    LOCKED,
}

/** The current student's own attempt on an exam. Null on [Exam.attempt] until they start. */
data class ExamAttemptSummary(
    val id: String,
    val status: ExamAttemptStatus,
    val submittedAt: LocalDateTime?,
    /** Normalized 0-100 score. Null until GRADED. */
    val totalScore: Int?,
)

/** One exam on the current student's roster, as returned by `GET /exams/me`. */
data class Exam(
    val id: String,
    val title: String,
    val subjectName: String,
    val ownerName: String,
    val displayStatus: ExamDisplayStatus,
    /** When false the exam has no window/timer: [openAt], [dueAt], [durationMinutes] are null. */
    val isScheduled: Boolean,
    val openAt: LocalDateTime?,
    val dueAt: LocalDateTime?,
    val durationMinutes: Int?,
    val questionCount: Int,
    /** Whether the owner reveals graded results to the student. */
    val showResults: Boolean,
    val attempt: ExamAttemptSummary?,
)

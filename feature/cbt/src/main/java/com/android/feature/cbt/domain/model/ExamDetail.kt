package com.android.feature.cbt.domain.model

import java.time.LocalDateTime

/** Mirrors the backend's `Exam.cameraMode` enum (webcam proctoring level). */
enum class ExamCameraMode {
    OFF,
    OPTIONAL,
    MANDATORY,
}

/** Full exam content for the pre-start detail screen, as returned by `GET /exams/{examId}`. */
data class ExamDetail(
    val id: String,
    val title: String,
    val subjectName: String,
    val ownerName: String,
    val displayStatus: ExamDisplayStatus,
    /** Sanitized rich-text instructions from the owner. Null when none were written. */
    val description: String?,
    val isScheduled: Boolean,
    val openAt: LocalDateTime?,
    val dueAt: LocalDateTime?,
    val durationMinutes: Int?,
    val questionCount: Int,
    /** How many of [questionCount] are drawn per attempt. Null shows them all. */
    val questionLimit: Int?,
    val passingScore: Int?,
    val showResults: Boolean,
    /** Whether a graded question's point value (max and earned) is revealed, independent of
     *  [showResults] — an owner can show the overall score/correctness while still withholding the
     *  point breakdown, or vice versa. */
    val showPoints: Boolean,
    /** Whether starting requires an access code — the passcode itself is never sent to a student. */
    val requiresPasscode: Boolean,
    val cameraMode: ExamCameraMode,
    val requireLocation: Boolean,
    val enforceIntegrity: Boolean,
    val appSwitchLimit: Int,
)

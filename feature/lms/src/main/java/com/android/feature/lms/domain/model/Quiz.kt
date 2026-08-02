package com.android.feature.lms.domain.model

import com.android.core.question.model.AnswerGrading
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question

/** Mirrors the server's `AssessmentStatus` for a quiz (`quiz.status`). */
enum class QuizStatus {
    DRAFT, PUBLISHED, CLOSED;

    companion object {
        fun fromString(value: String?): QuizStatus = when (value?.uppercase()) {
            "PUBLISHED" -> PUBLISHED
            "CLOSED" -> CLOSED
            else -> DRAFT
        }
    }
}

/** Mirrors the server's `AttemptStatus` for a quiz attempt. */
enum class QuizAttemptStatus {
    IN_PROGRESS, SUBMITTED, GRADED;

    companion object {
        fun fromStringOrNull(value: String?): QuizAttemptStatus? =
            entries.find { it.name == value?.uppercase() }
    }
}

/** The caller's most recent attempt, as echoed inside the quiz itself (`quiz.myLastAttempt`). */
data class QuizLastAttempt(
    val id: String,
    val status: QuizAttemptStatus,
    val totalScore: Int?,
)

/**
 * A course quiz (`quiz` schema) — the list-item shape returned by `GET /courses/{id}/quizzes` and,
 * with the same fields, by `GET /quizzes/{id}`.
 *
 * [myAttemptCount] / [myLastAttempt] are student-only: the server sends null for staff, which is why
 * both are nullable rather than defaulted to 0/absent.
 */
data class Quiz(
    val id: String,
    val courseId: String,
    val topicId: String?,
    val title: String,
    val descriptionHtml: String?,
    val status: QuizStatus,
    val openAt: String?,      // ISO-8601; formatted in UI
    val dueAt: String?,       // ISO-8601; formatted in UI
    /** True while a PUBLISHED quiz has not reached its `openAt` yet. */
    val isLocked: Boolean,
    val durationMinutes: Int?,
    val maxAttempts: Int,
    val showResults: Boolean,
    val showPoints: Boolean,
    val passingScore: Int?,
    val order: Int,
    val questionCount: Int,
    val totalPoints: Int,
    val myAttemptCount: Int?,
    val myLastAttempt: QuizLastAttempt?,
)

/** One row of the caller's attempt history (`quiz-attempt`, a student sees only their own). */
data class QuizAttemptSummary(
    val id: String,
    val quizId: String,
    val attemptNumber: Int,
    val status: QuizAttemptStatus,
    val startedAt: String?,
    val submittedAt: String?,
    /** Normalized 0-100 score; null until graded (or while results are withheld). */
    val totalScore: Int?,
)

/** The slice of the parent quiz echoed inside an attempt (`quiz-attempt-detail.quiz`). */
data class QuizAttemptQuizRef(
    val id: String,
    val title: String,
    val durationMinutes: Int?,
    val dueAt: String?,
    val showResults: Boolean,
    val showPoints: Boolean,
    val passingScore: Int?,
    val totalPoints: Int,
)

/**
 * Full attempt content (`quiz-attempt-detail`), returned identically by start, get and submit.
 *
 * [questions] arrive in this attempt's server-shuffled order (per the quiz's `shuffleQuestions`) —
 * render them as-is, never re-sort by [Question.order]. [answers]/[flagged]/[grading] are all keyed
 * by [Question.id], not by the answer's own id, since that is what every screen looks up.
 */
data class QuizAttemptDetail(
    val id: String,
    val quizId: String,
    val attemptNumber: Int,
    val status: QuizAttemptStatus,
    val startedAt: String?,
    val submittedAt: String?,
    /** Normalized 0-100 score; null until graded (or while results are withheld). */
    val totalScore: Int?,
    val quiz: QuizAttemptQuizRef,
    val questions: List<Question>,
    val answers: Map<String, AnswerResponse>,
    /** Question ids the student marked for review; round-trips through autosave. */
    val flagged: Set<String>,
    val grading: Map<String, AnswerGrading>,
)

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

/**
 * Mirrors the server's `AttemptStatus` for a quiz attempt.
 *
 * [LOCKED]: a strict quiz's attempt reached `appSwitchLimit` (SG-245). Scored like a submit and
 * handed in; a course teacher can reopen it, which puts it back to [IN_PROGRESS].
 *
 * [UNKNOWN] stands for any status this build does not know yet, so a row the server adds a status
 * to stays on screen instead of vanishing (and taking "Mulai" back with it, as LOCKED once did).
 */
enum class QuizAttemptStatus {
    IN_PROGRESS, SUBMITTED, GRADED, LOCKED, UNKNOWN;

    /** Handed in: counts as done in the classwork list. [UNKNOWN] is not assumed to be. */
    val isHandedIn: Boolean get() = this == SUBMITTED || this == GRADED || this == LOCKED

    companion object {
        fun fromString(value: String?): QuizAttemptStatus =
            entries.find { it != UNKNOWN && it.name == value?.uppercase() } ?: UNKNOWN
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
    /** Strict mode (SG-245): starting an attempt needs the access code the teacher hands out. The
     *  code itself never reaches a student. */
    val requiresPasscode: Boolean = false,
    /** Strict mode: leaving the app while taking it counts toward [appSwitchLimit], and the attempt
     *  locks at the limit. */
    val enforceIntegrity: Boolean = false,
    val appSwitchLimit: Int = 0,
    /** A code or integrity is on. Such a quiz refuses a start that names no `surface`. */
    val isStrict: Boolean = false,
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
    /** Times the student left the app while the quiz enforced integrity. */
    val appSwitchCount: Int = 0,
) {
    /**
     * The score to show in the attempt list. A LOCKED attempt is scored like a submit, but its
     * score stays hidden, as on its result screen: a teacher's reset clears it and the student
     * carries on the same attempt.
     */
    val visibleScore: Int? get() = totalScore.takeIf { status != QuizAttemptStatus.LOCKED }
}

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
    /** Strict mode: report every leave of the app and hold the lockdown while IN_PROGRESS. */
    val enforceIntegrity: Boolean = false,
    val appSwitchLimit: Int = 0,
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
    val appSwitchCount: Int = 0,
)

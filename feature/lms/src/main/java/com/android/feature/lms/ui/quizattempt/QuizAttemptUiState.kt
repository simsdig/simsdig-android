package com.android.feature.lms.ui.quizattempt

import com.android.core.question.model.AnswerGrading
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question
import com.android.core.question.model.isAnswered
import com.android.feature.lms.domain.model.QuizAttemptQuizRef
import com.android.feature.lms.domain.model.QuizAttemptStatus

data class QuizAttemptUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val attemptId: String = "",
    val quiz: QuizAttemptQuizRef? = null,
    val status: QuizAttemptStatus? = null,
    val questions: List<Question> = emptyList(),
    /** Editable answers keyed by question id; seeded for every question on load. */
    val answers: Map<String, AnswerResponse> = emptyMap(),
    val flagged: Set<String> = emptySet(),
    val grading: Map<String, AnswerGrading> = emptyMap(),
    val totalScore: Int? = null,
    val submittedAt: String? = null,
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val isSubmitting: Boolean = false,
    val submitError: String? = null,
    /** Null when the attempt is untimed and the quiz has no deadline. */
    val remainingSeconds: Long? = null,
    val isTimeUp: Boolean = false,
    /** Leaves of the app counted so far on a strict quiz, seeded from the attempt (SG-253). */
    val appSwitchCount: Int = 0,
    /**
     * Bumped each time pinning should be asked for again after a return to the app, and only once
     * the leave's report has settled without locking the attempt (SG-253). Asking any earlier puts
     * the system's pin confirmation over a screen the report then locks.
     */
    val lockTaskRequest: Int = 0,
) {
    /** True once the attempt is no longer editable — the screen then shows the result instead. */
    val isFinished: Boolean get() = status != null && status != QuizAttemptStatus.IN_PROGRESS

    /** The attempt reached the quiz's app-switch limit: scored, and closed until a teacher reopens it. */
    val isLockedOut: Boolean get() = status == QuizAttemptStatus.LOCKED

    /**
     * Whether the strict-mode lockdown should hold right now: a quiz that enforces integrity, with
     * its attempt open and being answered. Released the moment it is submitted, locked or finished,
     * as the exam runner does — pinning is what makes the phone feel seized.
     */
    val integrityActive: Boolean
        get() = quiz?.enforceIntegrity == true &&
            status == QuizAttemptStatus.IN_PROGRESS &&
            !isLoading &&
            error == null &&
            !isSubmitting

    val answeredCount: Int
        get() = questions.count { question -> answers[question.id]?.isAnswered(question) == true }

    val unansweredCount: Int get() = questions.size - answeredCount

    /** Results are only ever shown when the quiz opts in; otherwise the review section is omitted. */
    val showResults: Boolean get() = quiz?.showResults == true

    val showPoints: Boolean get() = quiz?.showPoints == true

    val isPassing: Boolean?
        get() {
            val score = totalScore ?: return null
            val passing = quiz?.passingScore ?: return null
            return score >= passing
        }
}

sealed interface QuizAttemptEffect {
    data object NavigateBack : QuizAttemptEffect
    data class ShowToast(val message: String) : QuizAttemptEffect

    /** A leave of a strict quiz was counted; [message] says how many chances are left. */
    data class ShowAppSwitchWarning(val message: String) : QuizAttemptEffect
}

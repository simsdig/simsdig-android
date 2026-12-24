package com.android.feature.lms.ui.quizattempt

import com.android.core.assessment.integrity.BackOutCost
import com.android.core.question.model.AnswerGrading
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question
import com.android.core.question.model.isAnswered
import com.android.core.question.model.pickLimitUnsavedNote
import com.android.feature.lms.domain.model.QuizAttemptQuizRef
import com.android.feature.lms.domain.model.QuizAttemptStatus

data class QuizAttemptUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    // 404 on start/resume for a student: scheduled or gone (SG-353). Not a failure to retry.
    val isUnavailable: Boolean = false,
    // The attempt was deleted, or there is none to go back to (SG-769). Not a failure to retry either.
    val isAttemptGone: Boolean = false,
    // The start was held back or refused for want of a position (SG-733): the screen asks for one.
    val needsLocation: Boolean = false,
    // Why answering is blocked, null when it is not (SG-751).
    val locationBlock: String? = null,
    val isCheckingLocation: Boolean = false,
    val attemptId: String = "",
    val quiz: QuizAttemptQuizRef? = null,
    val status: QuizAttemptStatus? = null,
    val questions: List<Question> = emptyList(),
    val answers: Map<String, AnswerResponse> = emptyMap(),
    val flagged: Set<String> = emptySet(),
    val grading: Map<String, AnswerGrading> = emptyMap(),
    val totalScore: Int? = null,
    val submittedAt: String? = null,
    val isSaving: Boolean = false,
    val saveError: String? = null,
    // Answers autosave refused for ticking past the pick limit and not stored since (SG-348).
    val refusedQuestionIds: Set<String> = emptySet(),
    val isSubmitting: Boolean = false,
    val submitError: String? = null,
    val remainingSeconds: Long? = null,
    val isTimeUp: Boolean = false,
    val appSwitchCount: Int = 0,
    // Bumped only once a leave's report settled without locking: asking earlier puts the system's
    // pin confirmation over a screen the report then locks (SG-253).
    val lockTaskRequest: Int = 0,
    // Set while a confirmed back-out is under way, so the dialog keeps saying what was confirmed.
    val leavingCost: BackOutCost? = null,
) {
    val isFinished: Boolean get() = status != null && status != QuizAttemptStatus.IN_PROGRESS

    val isLockedOut: Boolean get() = status == QuizAttemptStatus.LOCKED

    val isSingleDevice: Boolean get() = quiz?.singleDevice == true

    val integrityActive: Boolean
        get() = quiz?.enforceIntegrity == true &&
            status == QuizAttemptStatus.IN_PROGRESS &&
            !isLoading &&
            error == null &&
            !isSubmitting &&
            // Turning a fake location app off means leaving this one, which must not cost a warning.
            locationBlock == null

    val backOutCost: BackOutCost
        get() = BackOutCost.of(integrityActive, quiz?.appSwitchLimit ?: 0, appSwitchCount)

    val isLeaving: Boolean get() = leavingCost != null

    val leaveDialogCost: BackOutCost get() = leavingCost ?: backOutCost

    // A refused answer is not on the server, so it does not count as answered when handing in.
    val answeredCount: Int
        get() = questions.count { question ->
            question.id !in refusedQuestionIds && answers[question.id]?.isAnswered(question) == true
        }

    val unansweredCount: Int get() = questions.size - answeredCount

    val unsavedPickNote: String? get() = pickLimitUnsavedNote(refusedQuestionIds, questions)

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
    data object Leave : QuizAttemptEffect
    data class ShowToast(val message: String) : QuizAttemptEffect

    data class ShowAppSwitchWarning(val message: String) : QuizAttemptEffect

    data class ShowLeaveFailed(val message: String) : QuizAttemptEffect

    data class ShowAnswersRefused(val message: String) : QuizAttemptEffect
}

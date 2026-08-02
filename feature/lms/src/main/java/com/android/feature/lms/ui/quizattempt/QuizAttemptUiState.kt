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
) {
    /** True once the attempt is no longer editable — the screen then shows the result instead. */
    val isFinished: Boolean get() = status != null && status != QuizAttemptStatus.IN_PROGRESS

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
}

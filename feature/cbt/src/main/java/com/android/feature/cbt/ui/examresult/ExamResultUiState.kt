package com.android.feature.cbt.ui.examresult

import com.android.core.question.model.AnswerGrading
import com.android.core.question.model.AnswerResponse
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.core.question.model.Question

data class ExamResultUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val attemptUnreachable: Boolean = false,
    val status: ExamAttemptStatus? = null,
    val navLocked: Boolean = false,
    val questions: List<Question> = emptyList(),
    val answers: Map<String, AnswerResponse> = emptyMap(),
    val answerGrading: Map<String, AnswerGrading> = emptyMap(),
    val totalScore: Int? = null,
    val showResults: Boolean = false,
    val showPoints: Boolean = false,
    val passingScore: Int? = null,
) {
    val effectiveLocked: Boolean get() = status?.let { it == ExamAttemptStatus.LOCKED } ?: navLocked

    val resultsVisible: Boolean get() = !effectiveLocked && status == ExamAttemptStatus.GRADED && showResults

    val isWaitingForGrading: Boolean get() = !effectiveLocked && status == ExamAttemptStatus.SUBMITTED

    val isHiddenByTeacher: Boolean get() = !effectiveLocked && status == ExamAttemptStatus.GRADED && !showResults

    fun gradingFor(question: Question): AnswerGrading =
        answerGrading[question.id] ?: AnswerGrading(isCorrect = false, earnedPoints = 0, feedback = null)
}

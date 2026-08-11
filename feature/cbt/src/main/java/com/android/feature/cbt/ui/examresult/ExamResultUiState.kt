package com.android.feature.cbt.ui.examresult

import com.android.core.question.model.AnswerGrading
import com.android.core.question.model.AnswerResponse
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.core.question.model.Question

data class ExamResultUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    /** True when the attempt this screen was opened for can no longer be read (AND-96): CR-646
     *  deletes the row on a reset, so the id carried here — from the list, the detail screen, or a
     *  submit that happened before the reset — resolves to a 404, and a roster removal reads the
     *  same way. [error] still carries which one it was; this only says the load will never succeed,
     *  so the screen explains itself instead of offering a "Coba lagi" that cannot help. */
    val attemptUnreachable: Boolean = false,
    val status: ExamAttemptStatus? = null,
    /** Seeded from the `locked` nav arg (set by the caller before this screen's own fetch resolves)
     *  and confirmed/corrected once [status] loads — see [effectiveLocked]. */
    val navLocked: Boolean = false,
    val questions: List<Question> = emptyList(),
    val answers: Map<String, AnswerResponse> = emptyMap(),
    val answerGrading: Map<String, AnswerGrading> = emptyMap(),
    /** Normalized 0-100 score. Null until GRADED. */
    val totalScore: Int? = null,
    /** Fetched independently via the exam detail endpoint (mirrors the runner's own `cameraMode`
     *  fetch) — a failure here just leaves these at their safe defaults, which read as "results
     *  withheld" rather than break the screen. */
    val showResults: Boolean = false,
    val showPoints: Boolean = false,
    val passingScore: Int? = null,
) {
    /** [status] is the ground truth once loaded; [navLocked] only covers the gap before it is. */
    val effectiveLocked: Boolean get() = status?.let { it == ExamAttemptStatus.LOCKED } ?: navLocked

    /** The one gate for showing any per-question grading — matches the exam owner's `showResults`
     *  toggle exactly (see [AnswerGrading] KDoc): everything is withheld until both are true. */
    val resultsVisible: Boolean get() = !effectiveLocked && status == ExamAttemptStatus.GRADED && showResults

    val isWaitingForGrading: Boolean get() = !effectiveLocked && status == ExamAttemptStatus.SUBMITTED

    val isHiddenByTeacher: Boolean get() = !effectiveLocked && status == ExamAttemptStatus.GRADED && !showResults

    /** Missing grading for an answered-or-not question defaults to "wrong, 0 points" — the exam
     *  attempt endpoint's own contract: a question left unanswered still scores 0 on submit. */
    fun gradingFor(question: Question): AnswerGrading =
        answerGrading[question.id] ?: AnswerGrading(isCorrect = false, earnedPoints = 0, feedback = null)
}

package com.android.feature.cbt.domain.model

import com.android.core.question.model.AnswerGrading
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question
import java.time.LocalDateTime

/**
 * Full attempt content for the exam-taking runner, as returned by `GET /exam-attempts/{attemptId}`.
 * [questions] arrive in the server-shuffled order for this attempt (per `Exam.shuffleQuestions`) —
 * the runner must render them as-is, never re-sort by [Question.order].
 */
data class ExamAttemptDetail(
    val attemptId: String,
    val examId: String,
    val status: ExamAttemptStatus,
    /** Counts down to this; null means unscheduled (no time limit). Never recomputed client-side. */
    val deadline: LocalDateTime?,
    val questions: List<Question>,
    /** Answers saved so far, keyed by [Question.id]. Empty until the first autosave (AND-50). */
    val answers: Map<String, AnswerResponse>,
    /** Grading per answered question, keyed by [Question.id] (AND-54). Absent for a question with
     *  no saved answer, or while grading is withheld — see [AnswerGrading]. */
    val answerGrading: Map<String, AnswerGrading> = emptyMap(),
    /** Normalized 0-100 score (AND-54). Null until the attempt is GRADED. */
    val totalScore: Int? = null,
    /** Switches recorded so far (AND-51) — seeds the runner so a resumed attempt (relaunch after an
     *  earlier violation) starts from the true count instead of assuming zero. */
    val appSwitchCount: Int,
)

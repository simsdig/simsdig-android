package com.android.feature.cbt.domain.model

import java.time.LocalDateTime

/** Mirrors the backend's `ExamQuestion.type` enum (see Question JSON contract, CR-422). */
enum class ExamQuestionType {
    MULTIPLE_CHOICE,
    MULTIPLE_ANSWER,
    TRUE_FALSE,
    SHORT_ANSWER,
    MATCHING,
    ORDERING,
    FILL_BLANK,
    NUMERIC,
    ESSAY,
}

/**
 * A selectable option/item, reused for MC/MA options, MATCHING left/right, and ORDERING items.
 *
 * [text] is sanitized HTML for MULTIPLE_CHOICE and MULTIPLE_ANSWER since CR-579 — it may be an
 * `<img>` or an empty `<span data-latex="…">` rather than words, so it is rendered through
 * `ExamRichText`, never as a bare string. MATCHING and ORDERING items stayed plain text.
 */
data class ExamOption(val id: String, val text: String)

/**
 * A frozen exam question as seen by the student inside their own attempt (`answerKey` is never sent
 * to a student, so it has no representation here). [text] is sanitized HTML from the server and is
 * rendered as such — formatting, images and formulas included.
 */
data class ExamQuestion(
    val id: String,
    val order: Int,
    val type: ExamQuestionType,
    val text: String,
    /** MULTIPLE_CHOICE / MULTIPLE_ANSWER. */
    val options: List<ExamOption> = emptyList(),
    /** MATCHING. */
    val matchingLeft: List<ExamOption> = emptyList(),
    val matchingRight: List<ExamOption> = emptyList(),
    /** ORDERING, in the server-shuffled starting order. */
    val orderingItems: List<ExamOption> = emptyList(),
    /** FILL_BLANK — only ids; the blank's position lives inside [text]. */
    val blankIds: List<String> = emptyList(),
    /** NUMERIC, e.g. "kg". Null when the question has no unit. */
    val numericUnit: String? = null,
    /** Points this question is worth. Null for a student when the exam's `showPoints` is false —
     *  the same per-audience stripping the server applies to `answerKey`. */
    val points: Int? = null,
)

/**
 * The student's in-progress response to one question, shaped per [ExamQuestion.type] to mirror the
 * server's response JSON contract (see `exam-answer.response`). Held client-side only for AND-49 —
 * saving it to the server is AND-50's autosave flow.
 */
sealed interface ExamAnswerResponse {
    data class SingleChoice(val selectedOptionId: String?) : ExamAnswerResponse
    data class MultipleChoice(val selectedOptionIds: Set<String>) : ExamAnswerResponse
    data class TrueFalseAnswer(val value: Boolean?) : ExamAnswerResponse
    data class ShortAnswer(val text: String) : ExamAnswerResponse
    /** leftId -> rightId. */
    data class Matching(val pairs: Map<String, String>) : ExamAnswerResponse
    /** Item ids in the student's chosen order. */
    data class Ordering(val order: List<String>) : ExamAnswerResponse
    /** blankId -> filled text. */
    data class FillBlank(val blanks: Map<String, String>) : ExamAnswerResponse
    data class Numeric(val value: Double?) : ExamAnswerResponse
    data class Essay(val text: String) : ExamAnswerResponse
}

/** An empty starting response for a freshly-rendered question of [type]. */
fun emptyResponseFor(type: ExamQuestionType): ExamAnswerResponse = when (type) {
    ExamQuestionType.MULTIPLE_CHOICE -> ExamAnswerResponse.SingleChoice(null)
    ExamQuestionType.MULTIPLE_ANSWER -> ExamAnswerResponse.MultipleChoice(emptySet())
    ExamQuestionType.TRUE_FALSE -> ExamAnswerResponse.TrueFalseAnswer(null)
    ExamQuestionType.SHORT_ANSWER -> ExamAnswerResponse.ShortAnswer("")
    ExamQuestionType.MATCHING -> ExamAnswerResponse.Matching(emptyMap())
    ExamQuestionType.ORDERING -> ExamAnswerResponse.Ordering(emptyList())
    ExamQuestionType.FILL_BLANK -> ExamAnswerResponse.FillBlank(emptyMap())
    ExamQuestionType.NUMERIC -> ExamAnswerResponse.Numeric(null)
    ExamQuestionType.ESSAY -> ExamAnswerResponse.Essay("")
}

/**
 * Whether [this] response counts as "answered" for the question navigator's indicator. An ORDERING
 * response is seeded with the full starting order the moment the question renders (there is always
 * a de facto order on screen), so it reads as answered as soon as every item is present — arranging
 * it is refining an answer, not creating one from nothing.
 */
fun ExamAnswerResponse.isAnswered(question: ExamQuestion): Boolean = when (this) {
    is ExamAnswerResponse.SingleChoice -> selectedOptionId != null
    is ExamAnswerResponse.MultipleChoice -> selectedOptionIds.isNotEmpty()
    is ExamAnswerResponse.TrueFalseAnswer -> value != null
    is ExamAnswerResponse.ShortAnswer -> text.isNotBlank()
    is ExamAnswerResponse.Matching ->
        question.matchingLeft.isNotEmpty() && pairs.keys.containsAll(question.matchingLeft.map { it.id })
    is ExamAnswerResponse.Ordering -> order.size == question.orderingItems.size && order.isNotEmpty()
    is ExamAnswerResponse.FillBlank ->
        question.blankIds.isNotEmpty() && question.blankIds.all { blanks[it]?.isNotBlank() == true }
    is ExamAnswerResponse.Numeric -> value != null
    is ExamAnswerResponse.Essay -> text.isNotBlank()
}

/**
 * Grading for one saved answer (AND-54): all three fields stay null for a student until the attempt
 * is GRADED and the exam's `showResults` is enabled — the server strips them itself, this is just
 * their client-side shape. [earnedPoints] additionally respects `showPoints` independently of
 * `showResults` (an owner can reveal correctness/feedback while still withholding the point count).
 */
data class ExamAnswerGrading(
    val isCorrect: Boolean?,
    val earnedPoints: Int?,
    val feedback: String?,
)

/**
 * Full attempt content for the exam-taking runner, as returned by `GET /exam-attempts/{attemptId}`.
 * [questions] arrive in the server-shuffled order for this attempt (per `Exam.shuffleQuestions`) —
 * the runner must render them as-is, never re-sort by [ExamQuestion.order].
 */
data class ExamAttemptDetail(
    val attemptId: String,
    val examId: String,
    val status: ExamAttemptStatus,
    /** Counts down to this; null means unscheduled (no time limit). Never recomputed client-side. */
    val deadline: LocalDateTime?,
    val questions: List<ExamQuestion>,
    /** Answers saved so far, keyed by [ExamQuestion.id]. Empty until the first autosave (AND-50). */
    val answers: Map<String, ExamAnswerResponse>,
    /** Grading per answered question, keyed by [ExamQuestion.id] (AND-54). Absent for a question with
     *  no saved answer, or while grading is withheld — see [ExamAnswerGrading]. */
    val answerGrading: Map<String, ExamAnswerGrading> = emptyMap(),
    /** Normalized 0-100 score (AND-54). Null until the attempt is GRADED. */
    val totalScore: Int? = null,
    /** Switches recorded so far (AND-51) — seeds the runner so a resumed attempt (relaunch after an
     *  earlier violation) starts from the true count instead of assuming zero. */
    val appSwitchCount: Int,
)

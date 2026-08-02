package com.android.core.question.model

/**
 * The nine question types of the backend's shared **Question JSON contract** (CR-422), spoken
 * identically by exams (`exam-question`) and quizzes (`quiz-question` / `attempt-question`).
 */
enum class QuestionType {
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
 * `QuestionRichText`, never as a bare string. MATCHING and ORDERING items stayed plain text.
 */
data class QuestionOption(val id: String, val text: String)

/**
 * A frozen question as seen by the person answering it inside their own attempt (`answerKey` is
 * never sent to them, so it has no representation here). [text] is sanitized HTML from the server
 * and is rendered as such — formatting, images and formulas included.
 */
data class Question(
    val id: String,
    val order: Int,
    val type: QuestionType,
    val text: String,
    /** MULTIPLE_CHOICE / MULTIPLE_ANSWER. */
    val options: List<QuestionOption> = emptyList(),
    /** MATCHING. */
    val matchingLeft: List<QuestionOption> = emptyList(),
    val matchingRight: List<QuestionOption> = emptyList(),
    /** ORDERING, in the server-shuffled starting order. */
    val orderingItems: List<QuestionOption> = emptyList(),
    /** FILL_BLANK — only ids; the blank's position lives inside [text]. */
    val blankIds: List<String> = emptyList(),
    /** NUMERIC, e.g. "kg". Null when the question has no unit. */
    val numericUnit: String? = null,
    /** Points this question is worth. Null when the assessment's `showPoints` is false — the same
     *  per-audience stripping the server applies to `answerKey`. */
    val points: Int? = null,
)

/**
 * The in-progress response to one question, shaped per [Question.type] to mirror the server's
 * response JSON contract (`exam-answer.response` / `quiz-answer.response`).
 */
sealed interface AnswerResponse {
    data class SingleChoice(val selectedOptionId: String?) : AnswerResponse
    data class MultipleChoice(val selectedOptionIds: Set<String>) : AnswerResponse
    data class TrueFalseAnswer(val value: Boolean?) : AnswerResponse
    data class ShortAnswer(val text: String) : AnswerResponse
    /** leftId -> rightId. */
    data class Matching(val pairs: Map<String, String>) : AnswerResponse
    /** Item ids in the chosen order. */
    data class Ordering(val order: List<String>) : AnswerResponse
    /** blankId -> filled text. */
    data class FillBlank(val blanks: Map<String, String>) : AnswerResponse
    data class Numeric(val value: Double?) : AnswerResponse
    data class Essay(val text: String) : AnswerResponse
}

/** An empty starting response for a freshly-rendered question of [type]. */
fun emptyResponseFor(type: QuestionType): AnswerResponse = when (type) {
    QuestionType.MULTIPLE_CHOICE -> AnswerResponse.SingleChoice(null)
    QuestionType.MULTIPLE_ANSWER -> AnswerResponse.MultipleChoice(emptySet())
    QuestionType.TRUE_FALSE -> AnswerResponse.TrueFalseAnswer(null)
    QuestionType.SHORT_ANSWER -> AnswerResponse.ShortAnswer("")
    QuestionType.MATCHING -> AnswerResponse.Matching(emptyMap())
    QuestionType.ORDERING -> AnswerResponse.Ordering(emptyList())
    QuestionType.FILL_BLANK -> AnswerResponse.FillBlank(emptyMap())
    QuestionType.NUMERIC -> AnswerResponse.Numeric(null)
    QuestionType.ESSAY -> AnswerResponse.Essay("")
}

/**
 * The starting response for [question] when nothing has been saved for it yet. ORDERING is seeded
 * with the full server-shuffled order rather than an empty list: there is always a de facto order on
 * screen, so an empty response would be the one shape the UI can never show.
 */
fun initialResponseFor(question: Question): AnswerResponse = when (question.type) {
    QuestionType.ORDERING -> AnswerResponse.Ordering(question.orderingItems.map { it.id })
    else -> emptyResponseFor(question.type)
}

/**
 * Whether [this] response counts as "answered" for a progress/navigator indicator. An ORDERING
 * response reads as answered as soon as every item is present (see [initialResponseFor]) —
 * arranging it is refining an answer, not creating one from nothing.
 */
fun AnswerResponse.isAnswered(question: Question): Boolean = when (this) {
    is AnswerResponse.SingleChoice -> selectedOptionId != null
    is AnswerResponse.MultipleChoice -> selectedOptionIds.isNotEmpty()
    is AnswerResponse.TrueFalseAnswer -> value != null
    is AnswerResponse.ShortAnswer -> text.isNotBlank()
    is AnswerResponse.Matching ->
        question.matchingLeft.isNotEmpty() && pairs.keys.containsAll(question.matchingLeft.map { it.id })
    is AnswerResponse.Ordering -> order.size == question.orderingItems.size && order.isNotEmpty()
    is AnswerResponse.FillBlank ->
        question.blankIds.isNotEmpty() && question.blankIds.all { blanks[it]?.isNotBlank() == true }
    is AnswerResponse.Numeric -> value != null
    is AnswerResponse.Essay -> text.isNotBlank()
}

/**
 * Grading for one saved answer. All three fields stay null until the attempt is graded and the
 * assessment's `showResults` is enabled — the server strips them itself, this is just their
 * client-side shape. [earnedPoints] additionally respects `showPoints` independently of
 * `showResults` (an owner can reveal correctness/feedback while still withholding the point count).
 */
data class AnswerGrading(
    val isCorrect: Boolean?,
    val earnedPoints: Int?,
    val feedback: String?,
) {
    /** True when the server actually revealed something — an all-null grading is "not yet". */
    val hasAnything: Boolean get() = isCorrect != null || earnedPoints != null || !feedback.isNullOrBlank()
}

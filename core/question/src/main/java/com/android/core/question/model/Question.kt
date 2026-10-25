package com.android.core.question.model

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

data class QuestionOption(val id: String, val text: String)

data class Question(
    val id: String,
    val order: Int,
    val type: QuestionType,
    val text: String,
    val options: List<QuestionOption> = emptyList(),
    val matchingLeft: List<QuestionOption> = emptyList(),
    val matchingRight: List<QuestionOption> = emptyList(),
    val orderingItems: List<QuestionOption> = emptyList(),
    val blankIds: List<String> = emptyList(),
    val numericUnit: String? = null,
    val points: Int? = null,
)

sealed interface AnswerResponse {
    data class SingleChoice(val selectedOptionId: String?) : AnswerResponse
    data class MultipleChoice(val selectedOptionIds: Set<String>) : AnswerResponse
    data class TrueFalseAnswer(val value: Boolean?) : AnswerResponse
    data class ShortAnswer(val text: String) : AnswerResponse
    data class Matching(val pairs: Map<String, String>) : AnswerResponse
    data class Ordering(val order: List<String>) : AnswerResponse
    data class FillBlank(val blanks: Map<String, String>) : AnswerResponse
    data class Numeric(val value: Double?) : AnswerResponse
    data class Essay(val text: String) : AnswerResponse
}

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

/** ORDERING starts as the full server-shuffled order, so it already counts as answered. */
fun initialResponseFor(question: Question): AnswerResponse = when (question.type) {
    QuestionType.ORDERING -> AnswerResponse.Ordering(question.orderingItems.map { it.id })
    else -> emptyResponseFor(question.type)
}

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

data class AnswerGrading(
    val isCorrect: Boolean?,
    val earnedPoints: Int?,
    val feedback: String?,
) {
    val hasAnything: Boolean get() = isCorrect != null || earnedPoints != null || !feedback.isNullOrBlank()
}

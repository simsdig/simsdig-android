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
    /** MULTIPLE_ANSWER only: the most options the server stores, past which it refuses the answer. Null is no limit. */
    val pickLimit: Int? = null,
)

/**
 * The picks after ticking or unticking [optionId]. A tick past [Question.pickLimit] changes nothing, because the
 * server would refuse the whole answer; unticking always works, so an answer stored over the limit can be fixed.
 */
fun Question.toggledPicks(current: Set<String>, optionId: String, checked: Boolean): Set<String> = when {
    !checked -> current - optionId
    optionId in current -> current
    isPickLimitReached(current) -> current
    else -> current + optionId
}

fun Question.isPickLimitReached(picks: Set<String>): Boolean = pickLimit?.let { picks.size >= it } == true

sealed interface AnswerResponse {
    data class SingleChoice(val selectedOptionId: String?) : AnswerResponse
    data class MultipleChoice(val selectedOptionIds: Set<String>) : AnswerResponse
    data class TrueFalseAnswer(val value: Boolean?) : AnswerResponse
    data class ShortAnswer(val text: String) : AnswerResponse
    data class Matching(val pairs: Map<String, String>) : AnswerResponse
    data class Ordering(val order: List<String>) : AnswerResponse
    data class FillBlank(val blanks: Map<String, String>) : AnswerResponse

    /** The text stays as typed. [value] is what is sent, null while the text is no number. */
    data class Numeric(val text: String) : AnswerResponse {
        val value: Double? get() = NumericText.parse(text)
    }

    /** [storedHtml] is what the server holds, kept so that a save does not strip formatting done on web. */
    data class Essay(val text: String, val storedHtml: String = "") : AnswerResponse
}

fun emptyResponseFor(type: QuestionType): AnswerResponse = when (type) {
    QuestionType.MULTIPLE_CHOICE -> AnswerResponse.SingleChoice(null)
    QuestionType.MULTIPLE_ANSWER -> AnswerResponse.MultipleChoice(emptySet())
    QuestionType.TRUE_FALSE -> AnswerResponse.TrueFalseAnswer(null)
    QuestionType.SHORT_ANSWER -> AnswerResponse.ShortAnswer("")
    QuestionType.MATCHING -> AnswerResponse.Matching(emptyMap())
    QuestionType.ORDERING -> AnswerResponse.Ordering(emptyList())
    QuestionType.FILL_BLANK -> AnswerResponse.FillBlank(emptyMap())
    QuestionType.NUMERIC -> AnswerResponse.Numeric("")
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

    /** Null while ungraded. Partial is the server's partial credit (SG-285): not correct, yet some points earned. */
    val verdict: AnswerVerdict?
        get() = when {
            isCorrect == null -> null
            isCorrect -> AnswerVerdict.CORRECT
            (earnedPoints ?: 0) > 0 -> AnswerVerdict.PARTIAL
            else -> AnswerVerdict.WRONG
        }

    /** "x/y poin", or "x poin" when the question's points are unknown; null when nothing was earned yet. */
    fun pointsLabel(points: Int?): String? {
        val earned = earnedPoints ?: return null
        return if (points != null) "$earned/$points poin" else "$earned poin"
    }
}

enum class AnswerVerdict(val label: String) {
    CORRECT("Benar"),
    PARTIAL("Sebagian benar"),
    WRONG("Salah"),
}

/** The navigator numbers (1-based, paper order) of [ids]; an id not on the paper is skipped. */
fun questionNumbersOf(ids: Set<String>, questions: List<Question>): List<Int> =
    questions.mapIndexedNotNull { index, question -> (index + 1).takeIf { question.id in ids } }

/** The warning for answers autosave refused for ticking past the limit, the same wording as web. Null when none. */
fun pickLimitRefusalMessage(refusedIds: Set<String>, questions: List<Question>): String? {
    if (refusedIds.isEmpty()) return null
    val label = refusedLabel(refusedIds, questions)
    return "Jawaban $label tidak tersimpan karena jumlah pilihannya melebihi yang diminta. " +
        "Kurangi pilihan pada soal tersebut agar jawabannya tersimpan."
}

/** The submit confirmation's line for refused answers, as web lists them beside the unanswered count. */
fun pickLimitUnsavedNote(refusedIds: Set<String>, questions: List<Question>): String? {
    if (refusedIds.isEmpty()) return null
    val label = refusedLabel(refusedIds, questions)
    return "Jawaban $label belum tersimpan karena pilihannya melebihi batas."
}

private fun refusedLabel(refusedIds: Set<String>, questions: List<Question>): String {
    val numbers = questionNumbersOf(refusedIds, questions)
    return if (numbers.isNotEmpty()) "soal nomor ${numbers.joinToString(", ")}" else "salah satu soal"
}

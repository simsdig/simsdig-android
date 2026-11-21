package com.android.core.question.data.dto

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

data class QuestionOptionDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("text") val text: String? = null,
)

data class QuestionBlankDto(
    @SerializedName("id") val id: String? = null,
)

data class QuestionContentDto(
    @SerializedName("options") val options: List<QuestionOptionDto>? = null,
    @SerializedName("left") val left: List<QuestionOptionDto>? = null,
    @SerializedName("right") val right: List<QuestionOptionDto>? = null,
    @SerializedName("items") val items: List<QuestionOptionDto>? = null,
    @SerializedName("blanks") val blanks: List<QuestionBlankDto>? = null,
    @SerializedName("unit") val unit: String? = null,
)

data class QuestionDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("order") val order: Int? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("text") val text: String? = null,
    @SerializedName("content") val content: QuestionContentDto? = null,
    @SerializedName("points") val points: Int? = null,
    // MULTIPLE_ANSWER only: how many options are correct, which is also the most a student may tick.
    @SerializedName("correctCount") val correctCount: Int? = null,
)

data class MatchPairDto(
    @SerializedName("leftId") val leftId: String? = null,
    @SerializedName("rightId") val rightId: String? = null,
)

data class BlankAnswerDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("text") val text: String? = null,
)

/** [selected]/[value] stay JsonElement: their shape depends on the paired question type. */
data class AnswerResponseDto(
    @SerializedName("selected") val selected: JsonElement? = null,
    @SerializedName("value") val value: JsonElement? = null,
    @SerializedName("text") val text: String? = null,
    @SerializedName("pairs") val pairs: List<MatchPairDto>? = null,
    @SerializedName("order") val order: List<String>? = null,
    @SerializedName("blanks") val blanks: List<BlankAnswerDto>? = null,
)

/** The body of a quiz or exam autosave: the ids the server left unstored because they tick past the limit. */
data class AttemptAutosaveResultDto(
    @SerializedName("refusedQuestionIds") val refusedQuestionIds: List<String>? = null,
)

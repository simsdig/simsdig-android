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

/**
 * Per-type payload, see the Question JSON contract's `content`: MULTIPLE_CHOICE/MULTIPLE_ANSWER use
 * [options]; MATCHING uses [left]/[right]; ORDERING uses [items]; FILL_BLANK uses [blanks]; NUMERIC
 * uses [unit]. Unused fields are simply absent from the JSON for a given [QuestionDto.type].
 */
data class QuestionContentDto(
    @SerializedName("options") val options: List<QuestionOptionDto>? = null,
    @SerializedName("left") val left: List<QuestionOptionDto>? = null,
    @SerializedName("right") val right: List<QuestionOptionDto>? = null,
    @SerializedName("items") val items: List<QuestionOptionDto>? = null,
    @SerializedName("blanks") val blanks: List<QuestionBlankDto>? = null,
    @SerializedName("unit") val unit: String? = null,
)

/**
 * A question as seen by the person answering it (`exam-question` / `attempt-question`) — `answerKey`
 * is always null/absent for them; `points` is stripped the same way unless `showPoints` is enabled.
 */
data class QuestionDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("order") val order: Int? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("text") val text: String? = null,
    @SerializedName("content") val content: QuestionContentDto? = null,
    @SerializedName("points") val points: Int? = null,
)

data class MatchPairDto(
    @SerializedName("leftId") val leftId: String? = null,
    @SerializedName("rightId") val rightId: String? = null,
)

data class BlankAnswerDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("text") val text: String? = null,
)

/**
 * Per-type response, see the Question JSON contract's `response`. [selected] is a JSON string for
 * MULTIPLE_CHOICE or an array for MULTIPLE_ANSWER; [value] is a boolean for TRUE_FALSE or a number
 * for NUMERIC — both left as [JsonElement] since the shape depends on the paired question's type,
 * not on the answer alone.
 */
data class AnswerResponseDto(
    @SerializedName("selected") val selected: JsonElement? = null,
    @SerializedName("value") val value: JsonElement? = null,
    @SerializedName("text") val text: String? = null,
    @SerializedName("pairs") val pairs: List<MatchPairDto>? = null,
    @SerializedName("order") val order: List<String>? = null,
    @SerializedName("blanks") val blanks: List<BlankAnswerDto>? = null,
)

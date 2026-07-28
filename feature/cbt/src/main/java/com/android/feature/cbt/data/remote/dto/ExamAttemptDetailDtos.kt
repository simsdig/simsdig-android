package com.android.feature.cbt.data.remote.dto

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

/** `exam-attempt-detail` schema from `GET /exam-attempts/{attemptId}`. */
data class ExamAttemptDetailDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("examId") val examId: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("deadline") val deadline: String? = null,
    @SerializedName("questions") val questions: List<ExamQuestionDto>? = null,
    @SerializedName("answers") val answers: List<ExamAnswerDto>? = null,
    @SerializedName("appSwitchCount") val appSwitchCount: Int? = null,
)

data class ExamQuestionOptionDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("text") val text: String? = null,
)

data class ExamBlankDto(
    @SerializedName("id") val id: String? = null,
)

/**
 * Per-type payload, see the `exam-question.content` contract: MULTIPLE_CHOICE/MULTIPLE_ANSWER use
 * [options]; MATCHING uses [left]/[right]; ORDERING uses [items]; FILL_BLANK uses [blanks]; NUMERIC
 * uses [unit]. Unused fields are simply absent from the JSON for a given [ExamQuestionDto.type].
 */
data class ExamQuestionContentDto(
    @SerializedName("options") val options: List<ExamQuestionOptionDto>? = null,
    @SerializedName("left") val left: List<ExamQuestionOptionDto>? = null,
    @SerializedName("right") val right: List<ExamQuestionOptionDto>? = null,
    @SerializedName("items") val items: List<ExamQuestionOptionDto>? = null,
    @SerializedName("blanks") val blanks: List<ExamBlankDto>? = null,
    @SerializedName("unit") val unit: String? = null,
)

/** `exam-question` as seen by a student — `answerKey` and `points` are always null/absent for them. */
data class ExamQuestionDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("order") val order: Int? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("text") val text: String? = null,
    @SerializedName("content") val content: ExamQuestionContentDto? = null,
)

data class ExamMatchPairDto(
    @SerializedName("leftId") val leftId: String? = null,
    @SerializedName("rightId") val rightId: String? = null,
)

data class ExamBlankAnswerDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("text") val text: String? = null,
)

/**
 * Per-type student response, see the `exam-answer.response` contract. [selected] is a JSON string
 * for MULTIPLE_CHOICE or an array for MULTIPLE_ANSWER; [value] is a boolean for TRUE_FALSE or a
 * number for NUMERIC — both left as [JsonElement] since the shape depends on the paired question's
 * type, not on the answer alone.
 */
data class ExamAnswerResponseDto(
    @SerializedName("selected") val selected: JsonElement? = null,
    @SerializedName("value") val value: JsonElement? = null,
    @SerializedName("text") val text: String? = null,
    @SerializedName("pairs") val pairs: List<ExamMatchPairDto>? = null,
    @SerializedName("order") val order: List<String>? = null,
    @SerializedName("blanks") val blanks: List<ExamBlankAnswerDto>? = null,
)

data class ExamAnswerDto(
    @SerializedName("examQuestionId") val examQuestionId: String? = null,
    @SerializedName("response") val response: ExamAnswerResponseDto? = null,
)

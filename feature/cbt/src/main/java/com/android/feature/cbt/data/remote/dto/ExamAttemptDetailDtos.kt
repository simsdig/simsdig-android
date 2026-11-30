package com.android.feature.cbt.data.remote.dto

import com.android.core.question.data.dto.AnswerResponseDto
import com.android.core.question.data.dto.QuestionDto
import com.google.gson.annotations.SerializedName

data class ExamAttemptDetailDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("examId") val examId: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("deadline") val deadline: String? = null,
    @SerializedName("questions") val questions: List<QuestionDto>? = null,
    @SerializedName("answers") val answers: List<ExamAnswerDto>? = null,
    @SerializedName("appSwitchCount") val appSwitchCount: Int? = null,
    @SerializedName("totalScore") val totalScore: Int? = null,
    @SerializedName("participant") val participant: ExamAttemptParticipantDto? = null,
    @SerializedName("startedAt") val startedAt: String? = null,
    @SerializedName("submittedAt") val submittedAt: String? = null,
)

data class ExamAttemptParticipantDto(
    @SerializedName("userId") val userId: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("nisn") val nisn: String? = null,
)

data class ExamAnswerDto(
    @SerializedName("examQuestionId") val examQuestionId: String? = null,
    @SerializedName("response") val response: AnswerResponseDto? = null,
    @SerializedName("isCorrect") val isCorrect: Boolean? = null,
    @SerializedName("earnedPoints") val earnedPoints: Int? = null,
    @SerializedName("feedback") val feedback: String? = null,
)

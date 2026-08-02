package com.android.feature.cbt.data.remote.dto

import com.android.core.question.data.dto.AnswerResponseDto
import com.android.core.question.data.dto.QuestionDto
import com.google.gson.annotations.SerializedName

/**
 * `exam-attempt-detail` schema from `GET /exam-attempts/{attemptId}`. The question and response
 * payloads are the app-wide shared ones in :core:question — exams and quizzes speak the same
 * Question JSON contract (CR-422), so only the keys naming the *exam* side live here.
 */
data class ExamAttemptDetailDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("examId") val examId: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("deadline") val deadline: String? = null,
    @SerializedName("questions") val questions: List<QuestionDto>? = null,
    @SerializedName("answers") val answers: List<ExamAnswerDto>? = null,
    @SerializedName("appSwitchCount") val appSwitchCount: Int? = null,
    // Normalized 0-100 score (AND-54). Null until the attempt is GRADED.
    @SerializedName("totalScore") val totalScore: Int? = null,
)

/**
 * `exam-answer` schema. [isCorrect]/[earnedPoints]/[feedback] stay null for a student until the
 * attempt is GRADED and the exam's `showResults` is enabled (AND-54) — the server withholds them
 * itself, this DTO just carries whatever it sends.
 */
data class ExamAnswerDto(
    @SerializedName("examQuestionId") val examQuestionId: String? = null,
    @SerializedName("response") val response: AnswerResponseDto? = null,
    @SerializedName("isCorrect") val isCorrect: Boolean? = null,
    @SerializedName("earnedPoints") val earnedPoints: Int? = null,
    @SerializedName("feedback") val feedback: String? = null,
)

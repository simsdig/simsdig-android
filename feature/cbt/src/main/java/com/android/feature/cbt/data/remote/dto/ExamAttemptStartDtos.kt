package com.android.feature.cbt.data.remote.dto

import com.google.gson.annotations.SerializedName

/** `exam-attempt-start-request` — payload for `POST /exams/{examId}/attempts`. */
data class ExamAttemptStartRequestDto(
    @SerializedName("passcode") val passcode: String? = null,
    @SerializedName("deviceId") val deviceId: String,
    @SerializedName("surface") val surface: String = "MOBILE",
)

/**
 * Subset of `exam-attempt-detail` this feature needs. The response also carries `questions`/
 * `answers`, left undeclared here (Gson ignores unmapped fields) since AND-48 stops at binding the
 * attempt — the exam-taking runner (AND-49) is what actually consumes those.
 */
data class ExamAttemptDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("examId") val examId: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("startedAt") val startedAt: String? = null,
    @SerializedName("deadline") val deadline: String? = null,
)

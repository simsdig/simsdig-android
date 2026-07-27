package com.android.feature.cbt.data.remote.dto

import com.google.gson.annotations.SerializedName

/** `exam-me-item` schema from `GET /exams/me` — an `exam` plus the student's own attempt summary. */
data class ExamMeItemDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("subject") val subject: ExamSubjectDto? = null,
    @SerializedName("owner") val owner: ExamOwnerDto? = null,
    @SerializedName("displayStatus") val displayStatus: String? = null,
    @SerializedName("isScheduled") val isScheduled: Boolean? = null,
    @SerializedName("openAt") val openAt: String? = null,
    @SerializedName("dueAt") val dueAt: String? = null,
    @SerializedName("durationMinutes") val durationMinutes: Int? = null,
    @SerializedName("questionCount") val questionCount: Int? = null,
    @SerializedName("showResults") val showResults: Boolean? = null,
    @SerializedName("attempt") val attempt: ExamAttemptSummaryDto? = null,
)

data class ExamSubjectDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
)

data class ExamOwnerDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
)

data class ExamAttemptSummaryDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("submittedAt") val submittedAt: String? = null,
    @SerializedName("totalScore") val totalScore: Int? = null,
)

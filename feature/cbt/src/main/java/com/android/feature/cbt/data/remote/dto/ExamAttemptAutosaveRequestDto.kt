package com.android.feature.cbt.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * `exam-attempt-autosave-request` — payload for `PATCH /exam-attempts/{attemptId}`. Answers are
 * upserted per [ExamAnswerDto.examQuestionId]; send only what changed since the last save, omitted
 * questions are left untouched server-side.
 */
data class ExamAttemptAutosaveRequestDto(
    @SerializedName("answers") val answers: List<ExamAnswerDto>,
)

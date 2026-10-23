package com.android.feature.cbt.data.remote.dto

import com.google.gson.annotations.SerializedName

data class ExamAttemptAutosaveRequestDto(
    @SerializedName("answers") val answers: List<ExamAnswerDto>,
)

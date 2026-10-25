package com.android.feature.studentcard.domain.model

data class StudentCardRefusal(
    val code: String? = null,

    val message: String,

    val fixableInApp: Boolean = false,

    val retryable: Boolean = false,
)

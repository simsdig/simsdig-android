package com.android.feature.cbt.ui.examstart

data class ExamStartUiState(
    val passcode: String = "",
    val submitting: Boolean = false,
    val submitError: String? = null,
    val integrityRecheckable: Boolean = false,
    val integrityOpensDeveloperOptions: Boolean = false,
)

sealed interface ExamStartEffect {
    data class NavigateToRunner(val examId: String, val attemptId: String) : ExamStartEffect
}

package com.android.feature.cbt.ui.examstart

data class ExamStartUiState(
    val passcode: String = "",
    val submitting: Boolean = false,
    /** Inline error under the passcode field, cleared as the user retypes. */
    val submitError: String? = null,
)

/** One-off UI effects. User intents are plain public functions on the ViewModel. */
sealed interface ExamStartEffect {
    data class NavigateToRunner(val examId: String, val attemptId: String) : ExamStartEffect
}

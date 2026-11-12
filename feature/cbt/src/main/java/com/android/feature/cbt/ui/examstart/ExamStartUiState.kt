package com.android.feature.cbt.ui.examstart

data class ExamStartUiState(
    val passcode: String = "",
    val submitting: Boolean = false,
    val submitError: String? = null,
    val integrityRecheckable: Boolean = false,
    val integrityOpensDeveloperOptions: Boolean = false,
    /** Reached from "Lanjutkan Ujian": the code goes with the same start call, which resumes the attempt. */
    val resume: Boolean = false,
) {
    val actionLabel: String get() = if (resume) "Lanjutkan Ujian" else "Mulai Ujian"
    val instruction: String
        get() = if (resume) {
            "Minta kode akses ujian ke pengawas ruangan untuk melanjutkan."
        } else {
            "Minta kode akses ujian ke pengawas ruangan sebelum memulai."
        }
}

sealed interface ExamStartEffect {
    data class NavigateToRunner(val examId: String, val attemptId: String) : ExamStartEffect
}

package com.android.feature.cbt.ui.examstart

import com.android.feature.cbt.ui.components.ExamLocationAccess

data class ExamStartUiState(
    val passcode: String = "",
    val submitting: Boolean = false,
    val submitError: String? = null,
    val integrityRecheckable: Boolean = false,
    val integrityOpensDeveloperOptions: Boolean = false,
    /** Reached from "Lanjutkan Ujian": the code goes with the same start call, which resumes the attempt. */
    val resume: Boolean = false,
    val requireLocation: Boolean = false,
    val locationAccess: ExamLocationAccess = ExamLocationAccess.READY,
) {
    /** Set while a location-required exam cannot get a position yet; the button waits for it (SG-502). */
    val locationBlock: ExamLocationAccess?
        get() = locationAccess.takeIf { requireLocation && it != ExamLocationAccess.READY }

    val canSubmit: Boolean get() = !submitting && locationBlock == null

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

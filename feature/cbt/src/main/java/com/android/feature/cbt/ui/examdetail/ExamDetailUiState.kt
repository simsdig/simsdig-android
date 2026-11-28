package com.android.feature.cbt.ui.examdetail

import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDetail
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.ui.components.ExamLocationAccess

data class ExamDetailUiState(
    val isLoading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val exam: ExamDetail? = null,
    val displayStatus: ExamDisplayStatus = ExamDisplayStatus.NOT_STARTED,
    val attemptStatus: ExamAttemptStatus? = null,
    val attemptId: String? = null,
    val starting: Boolean = false,
    val startError: String? = null,
    val integrityRecheckable: Boolean = false,
    val integrityOpensDeveloperOptions: Boolean = false,
    val locationAccess: ExamLocationAccess = ExamLocationAccess.READY,
) {
    /** Set while a start or resume of a location-required exam cannot get a position yet (SG-502). */
    val locationBlock: ExamLocationAccess?
        get() = locationAccess.takeIf {
            exam?.requireLocation == true &&
                it != ExamLocationAccess.READY &&
                (primaryAction == ExamDetailAction.START || primaryAction == ExamDetailAction.RESUME)
        }

    val primaryActionEnabled: Boolean get() = !starting && locationBlock == null

    val primaryAction: ExamDetailAction?
        get() = when {
            exam == null -> null
            attemptStatus == ExamAttemptStatus.IN_PROGRESS && displayStatus == ExamDisplayStatus.FINISHED -> null
            attemptStatus == ExamAttemptStatus.IN_PROGRESS -> ExamDetailAction.RESUME
            attemptStatus == ExamAttemptStatus.SUBMITTED ||
                attemptStatus == ExamAttemptStatus.GRADED ||
                attemptStatus == ExamAttemptStatus.LOCKED -> ExamDetailAction.VIEW_RESULT
            attemptStatus == null && displayStatus == ExamDisplayStatus.ONGOING -> ExamDetailAction.START
            else -> null
        }

    val proofAvailable: Boolean
        get() = exam != null && attemptId != null &&
            (attemptStatus == ExamAttemptStatus.SUBMITTED || attemptStatus == ExamAttemptStatus.GRADED)

    val blockedMessage: String?
        get() = if (primaryAction != null || exam == null) {
            null
        } else if (attemptStatus == ExamAttemptStatus.IN_PROGRESS && displayStatus == ExamDisplayStatus.FINISHED) {
            "Waktu pengerjaan ujian ini sudah berakhir sebelum kamu menyelesaikannya."
        } else when (displayStatus) {
            ExamDisplayStatus.SCHEDULED -> "Ujian ini belum bisa dikerjakan sebelum jadwalnya dimulai."
            ExamDisplayStatus.FINISHED -> "Waktu pengerjaan ujian ini sudah berakhir."
            else -> "Ujian ini belum bisa dibuka."
        }
}

enum class ExamDetailAction {
    START,
    RESUME,
    VIEW_RESULT,
}

sealed interface ExamDetailEffect {
    data class NavigateToPasscode(
        val examId: String,
        val requireLocation: Boolean,
        val enforceIntegrity: Boolean,
        val resume: Boolean,
    ) : ExamDetailEffect
    data class NavigateToRunner(val examId: String, val attemptId: String) : ExamDetailEffect
    data class NavigateToResult(val examId: String, val attemptId: String, val locked: Boolean) : ExamDetailEffect
    data class NavigateToProof(val examId: String, val attemptId: String) : ExamDetailEffect
}

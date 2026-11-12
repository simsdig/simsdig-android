package com.android.feature.cbt.ui.examrunner

import com.android.core.assessment.integrity.BackOutCost
import com.android.core.assessment.integrity.LockTaskTier
import com.android.core.question.model.AnswerResponse
import com.android.feature.cbt.domain.model.ExamCameraMode
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import com.android.core.question.model.Question
import com.android.core.question.model.isAnswered
import java.time.LocalDateTime

data class ExamRunnerUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val examId: String = "",
    val attemptId: String = "",
    val questions: List<Question> = emptyList(),
    val answers: Map<String, AnswerResponse> = emptyMap(),
    val currentIndex: Int = 0,
    val deadline: LocalDateTime? = null,
    val remainingSeconds: Long? = null,
    val totalSeconds: Long? = null,
    val isTimeUp: Boolean = false,
    val isReadOnly: Boolean = false,
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val autosaveBlocked: Boolean = false,
    val isSubmitting: Boolean = false,
    val submitError: String? = null,
    val isSubmitted: Boolean = false,
    val appSwitchCount: Int = 0,
    val isAppSwitchLocked: Boolean = false,
    val attemptUnreachable: Boolean = false,
    val cameraMode: ExamCameraMode = ExamCameraMode.OFF,
    val displayStatus: ExamDisplayStatus = ExamDisplayStatus.ONGOING,
    val micUnmuted: Boolean = false,
    /** Defaults false so only an explicit server flag locks the exam down (AND-59). */
    val enforceIntegrity: Boolean = false,
    val appSwitchLimit: Int = 0,
    val lockTier: ExamLockTier = ExamLockTier.NONE,
    val lockTaskRequest: Int = 0,
    val isMockLocationBlocked: Boolean = false,
    val integrityBlock: ExamIntegrityFinding? = null,
    // Set while a confirmed back-out is under way, so the dialog keeps saying what was confirmed.
    val leavingCost: BackOutCost? = null,
) {
    val currentQuestion: Question? get() = questions.getOrNull(currentIndex)
    val isUnscheduled: Boolean get() = !isLoading && error == null && deadline == null
    val isLocked: Boolean
        get() = isTimeUp || isReadOnly || isSubmitting || isSubmitted || autosaveBlocked ||
            isAppSwitchLocked || isMockLocationBlocked || integrityBlock != null || attemptUnreachable
    val canFinish: Boolean
        get() = !isSubmitting && !isSubmitted && !isAppSwitchLocked && !attemptUnreachable
    val integrityActive: Boolean get() = enforceIntegrity && !isLoading && error == null && !isLocked
    /** Still being answered: leaves are reported and backing out asks first. */
    val isLive: Boolean get() = !isLoading && error == null && !isLocked
    val backOutCost: BackOutCost get() = BackOutCost.of(integrityActive, appSwitchLimit, appSwitchCount)
    val isLeaving: Boolean get() = leavingCost != null

    /** The lock banner's text for an integrity block, promising the exam carries on only when it really will. */
    val integrityBlockMessage: String?
        get() = integrityBlock?.let { block ->
            block.message + if (block.liftsByItself) {
                " Ujian lanjut sendiri setelah itu, atau ketuk \"Selesai Ujian\" untuk mengumpulkan " +
                    "jawaban yang sudah tersimpan."
            } else {
                " Ketuk \"Selesai Ujian\" untuk mengumpulkan jawaban yang sudah tersimpan."
            }
        }

    /** An app-switch lock wins the banner, so the button would sit under a message about something else. */
    val offersDeveloperOptions: Boolean
        get() = integrityBlock?.opensDeveloperOptions == true && !isAppSwitchLocked
    val leaveDialogCost: BackOutCost get() = leavingCost ?: backOutCost
    val answeredCount: Int get() = questions.count { answers[it.id]?.isAnswered(it) == true }
    val unansweredCount: Int get() = questions.size - answeredCount
    val timerFraction: Float? get() {
        val total = totalSeconds ?: return null
        val remaining = remainingSeconds ?: return null
        if (total <= 0) return null
        return (remaining.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }
}

typealias ExamLockTier = LockTaskTier

sealed interface ExamRunnerEffect {
    data class NavigateToResult(val examId: String, val attemptId: String, val locked: Boolean = false) :
        ExamRunnerEffect

    data class ShowAppSwitchWarning(val message: String) : ExamRunnerEffect

    data object Leave : ExamRunnerEffect

    data object ConfirmLeave : ExamRunnerEffect

    data class ShowLeaveFailed(val message: String) : ExamRunnerEffect

    data class ShowIntegrityBlocked(val message: String) : ExamRunnerEffect

    data class ShowIntegrityCleared(val message: String) : ExamRunnerEffect

    data class AttemptUnreachable(
        val examId: String,
        val displayStatus: ExamDisplayStatus,
        val message: String,
    ) : ExamRunnerEffect
}

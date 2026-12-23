package com.android.feature.cbt.ui.examrunner

import com.android.core.assessment.integrity.BackOutCost
import com.android.core.assessment.integrity.LockTaskTier
import com.android.core.question.model.AnswerResponse
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import com.android.core.question.model.Question
import com.android.core.question.model.isAnswered
import com.android.core.question.model.pickLimitUnsavedNote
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
    // Answers autosave refused for ticking past the pick limit and not stored since (SG-348).
    val refusedQuestionIds: Set<String> = emptySet(),
    val autosaveBlocked: Boolean = false,
    val isSubmitting: Boolean = false,
    val submitError: String? = null,
    val isHandInSlow: Boolean = false,
    val isSubmitted: Boolean = false,
    val appSwitchCount: Int = 0,
    val isAppSwitchLocked: Boolean = false,
    val attemptUnreachable: Boolean = false,
    val displayStatus: ExamDisplayStatus = ExamDisplayStatus.ONGOING,
    /** Defaults false so only an explicit server flag locks the exam down (AND-59). */
    val enforceIntegrity: Boolean = false,
    val appSwitchLimit: Int = 0,
    val lockTier: ExamLockTier = ExamLockTier.NONE,
    val lockTaskRequest: Int = 0,
    // Pin requests the student made from the gate; enough of them on a device that never pinned unlock the waiver.
    val pinAttempts: Int = 0,
    val pinEverHeld: Boolean = false,
    val pinWaived: Boolean = false,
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
    /** Over for good, unlike a block, a reload or a submit that may still fail. */
    val isOver: Boolean get() = isSubmitted || isReadOnly || isAppSwitchLocked || attemptUnreachable
    /** The time is up and the server has not confirmed the hand-in, which is retried until it has (SG-770). */
    val isHandInPending: Boolean get() = isTimeUp && !isOver
    val handInTitle: String
        get() = if (submitError == null && !isHandInSlow) "Waktu ujian habis" else "Ujian belum terkumpul"
    val handInMessage: String
        get() = when {
            submitError != null -> "$submitError\nAplikasi mencoba lagi otomatis. Jangan tutup halaman ini."
            isHandInSlow -> "Koneksi internet lambat atau terputus. Aplikasi masih mencoba."
            else -> "Mengumpulkan jawaban…"
        }
    /** Questions stay covered until the app is pinned (SG-479); a device that cannot pin may be waived through. */
    val needsPin: Boolean get() = integrityActive && lockTier == ExamLockTier.NONE && !pinWaived
    val canWaivePin: Boolean get() = !pinEverHeld && pinAttempts >= PIN_ATTEMPTS_BEFORE_WAIVER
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
    val answeredCount: Int get() = questions.count(::isAnswered)
    val unansweredCount: Int get() = questions.size - answeredCount
    val unsavedPickNote: String? get() = pickLimitUnsavedNote(refusedQuestionIds, questions)

    /** A refused answer is not on the server, so it is not answered as far as handing in goes. */
    fun isAnswered(question: Question): Boolean =
        question.id !in refusedQuestionIds && answers[question.id]?.isAnswered(question) == true
    val timerFraction: Float? get() {
        val total = totalSeconds ?: return null
        val remaining = remainingSeconds ?: return null
        if (total <= 0) return null
        return (remaining.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }
}

typealias ExamLockTier = LockTaskTier

/** Each request shows the system's pin confirmation again; past this many, the device is taken to be unable to pin. */
const val PIN_ATTEMPTS_BEFORE_WAIVER = 3

sealed interface ExamRunnerEffect {
    data class NavigateToResult(val examId: String, val attemptId: String, val locked: Boolean = false) :
        ExamRunnerEffect

    data class NavigateToProof(val examId: String, val attemptId: String) : ExamRunnerEffect

    data class ShowAppSwitchWarning(val message: String) : ExamRunnerEffect

    data object Leave : ExamRunnerEffect

    data object ConfirmLeave : ExamRunnerEffect

    data class ShowLeaveFailed(val message: String) : ExamRunnerEffect

    data class ShowIntegrityBlocked(val message: String) : ExamRunnerEffect

    data class ShowUnpinnedWarning(val message: String) : ExamRunnerEffect

    data class ShowIntegrityCleared(val message: String) : ExamRunnerEffect

    data class ShowAnswersRefused(val message: String) : ExamRunnerEffect

    data class AttemptUnreachable(
        val examId: String,
        val displayStatus: ExamDisplayStatus,
        val message: String,
    ) : ExamRunnerEffect
}

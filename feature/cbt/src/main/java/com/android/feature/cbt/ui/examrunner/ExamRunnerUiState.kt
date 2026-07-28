package com.android.feature.cbt.ui.examrunner

import com.android.feature.cbt.domain.model.ExamAnswerResponse
import com.android.feature.cbt.domain.model.ExamCameraMode
import com.android.feature.cbt.domain.model.ExamQuestion
import com.android.feature.cbt.domain.model.isAnswered
import java.time.LocalDateTime

data class ExamRunnerUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val examId: String = "",
    val attemptId: String = "",
    /** Server-shuffled order for this attempt — never re-sorted client-side. */
    val questions: List<ExamQuestion> = emptyList(),
    /** Keyed by [ExamQuestion.id]; seeded from the last autosave and updated locally as the student answers. */
    val answers: Map<String, ExamAnswerResponse> = emptyMap(),
    val currentIndex: Int = 0,
    /** Counts down to this. Null (once loaded) means the exam is unscheduled — no time limit. */
    val deadline: LocalDateTime? = null,
    val remainingSeconds: Long? = null,
    /** [remainingSeconds] the instant the countdown first ticked — the denominator for the timer ring. */
    val totalSeconds: Long? = null,
    val isTimeUp: Boolean = false,
    /** True when the loaded attempt wasn't IN_PROGRESS to begin with (e.g. already LOCKED elsewhere). */
    val isReadOnly: Boolean = false,
    /** True while a debounced `PATCH .../answers` autosave is in flight. */
    val isSaving: Boolean = false,
    /** Transient autosave failure message; cleared by the next successful save or a new edit. */
    val saveError: String? = null,
    /** True once the server has rejected an autosave because the attempt can no longer be changed
     *  (already SUBMITTED/GRADED elsewhere, or past `dueAt` + the 30s grace window). Further autosave
     *  attempts stop; the student can still tap "Selesai Ujian" to reconcile with the server. */
    val autosaveBlocked: Boolean = false,
    /** True while `POST .../submit` is in flight. Also blocks a second tap from firing a duplicate submit. */
    val isSubmitting: Boolean = false,
    /** Submit failure message, shown in the confirmation dialog with a retry affordance. */
    val submitError: String? = null,
    /** True once the server has confirmed the attempt is finalized (submitted just now, or found to
     *  already be SUBMITTED/GRADED when a submit was attempted). */
    val isSubmitted: Boolean = false,
    /** Switches reported so far (AND-51), seeded from the loaded attempt and updated after each
     *  report — the runner's own record of the last known count, so it can tell an incrementing
     *  report (`enforceIntegrity` on) apart from a no-op one (disabled) by comparing against it. */
    val appSwitchCount: Int = 0,
    /** True once an app-switch report reached the exam's `appSwitchLimit` and the server parked the
     *  attempt LOCKED — scored exactly like a normal submit, just for a reason other than the
     *  student's own tap. */
    val isAppSwitchLocked: Boolean = false,
    /** Fetched independently of the attempt itself (AND-52) via the exam detail endpoint — a
     *  failure to load it just leaves capture disabled (stays OFF), never blocking the exam. */
    val cameraMode: ExamCameraMode = ExamCameraMode.OFF,
    /** Committee's mute/unmute toggle for this attempt (AND-52), refreshed by polling while
     *  IN_PROGRESS. The recording controller only records while this is true. */
    val micUnmuted: Boolean = false,
) {
    val currentQuestion: ExamQuestion? get() = questions.getOrNull(currentIndex)
    val isUnscheduled: Boolean get() = !isLoading && error == null && deadline == null
    /** Answering/autosaving is blocked: time ran out, the attempt was already closed, or it's finalized. */
    val isLocked: Boolean
        get() = isTimeUp || isReadOnly || isSubmitting || isSubmitted || autosaveBlocked || isAppSwitchLocked
    /** "Selesai Ujian" stays tappable through every lock reason above except a submit already in
     *  flight or already finalized — a timed-out or autosave-blocked attempt still needs a way out.
     *  An integrity lock is excluded too: the attempt is already scored server-side and the runner
     *  is navigating away, so there is nothing left to submit. */
    val canFinish: Boolean get() = !isSubmitting && !isSubmitted && !isAppSwitchLocked
    val answeredCount: Int get() = questions.count { answers[it.id]?.isAnswered(it) == true }
    val unansweredCount: Int get() = questions.size - answeredCount
    /** Fraction of time left, for the countdown ring. Null when unscheduled or not yet ticked once. */
    val timerFraction: Float? get() {
        val total = totalSeconds ?: return null
        val remaining = remainingSeconds ?: return null
        if (total <= 0) return null
        return (remaining.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }
}

/** One-off UI effects. User intents are plain public functions on the ViewModel. */
sealed interface ExamRunnerEffect {
    /** [locked] distinguishes an integrity lockout (AND-51) from a normal finish, so the result
     *  screen can show the right one. */
    data class NavigateToResult(val examId: String, val attemptId: String, val locked: Boolean = false) :
        ExamRunnerEffect

    /** Shown as a toast after an app-switch report that actually incremented the count (AND-51) — a
     *  no-op report (`enforceIntegrity` disabled) never fires this. */
    data class ShowAppSwitchWarning(val message: String) : ExamRunnerEffect
}

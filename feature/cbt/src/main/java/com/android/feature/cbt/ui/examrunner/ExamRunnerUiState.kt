package com.android.feature.cbt.ui.examrunner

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
    /** Server-shuffled order for this attempt — never re-sorted client-side. */
    val questions: List<Question> = emptyList(),
    /** Keyed by [Question.id]; seeded from the last autosave and updated locally as the student answers. */
    val answers: Map<String, AnswerResponse> = emptyMap(),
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
    /** True once any attempt call has come back with one of CR-705's terminal refusals: the
     *  committee reset this student's answers (CR-646 deletes the row outright), they were removed
     *  from the roster, or the exam itself is gone. Terminal — every loop stops, the local answers
     *  are dropped, and the screen leaves for the exam page (AND-96). Never retried: there is
     *  nothing left on the server to reach. */
    val attemptUnreachable: Boolean = false,
    /** Fetched independently of the attempt itself (AND-52) via the exam detail endpoint — a
     *  failure to load it just leaves capture disabled (stays OFF), never blocking the exam. */
    val cameraMode: ExamCameraMode = ExamCameraMode.OFF,
    /** From the same exam-detail fetch as [cameraMode], carried only so the exam page the student is
     *  sent back to after a reset (AND-96) opens on the right status. Defaults to ONGOING, which is
     *  what an attempt being sat implies; the detail screen refetches and overrides it either way. */
    val displayStatus: ExamDisplayStatus = ExamDisplayStatus.ONGOING,
    /** Committee's mute/unmute toggle for this attempt (AND-52), refreshed by polling while
     *  IN_PROGRESS. The recording controller only records while this is true. */
    val micUnmuted: Boolean = false,
    /** The exam's `enforceIntegrity` flag (AND-59), from the same exam-detail fetch as [cameraMode].
     *  Every client-side restriction — screen-capture blocking, fullscreen, lock task, obscured-touch
     *  filtering, mock-location blocking — hangs off this; with it false the exam is sat normally.
     *  Defaults false so an exam only ever gets locked down on an explicit server say-so (a failed
     *  detail fetch degrades to a plain exam; the server-side app-switch counting that actually
     *  enforces the limit is unaffected either way). */
    val enforceIntegrity: Boolean = false,
    /** The exam's `appSwitchLimit`, from the same fetch — shown alongside [appSwitchCount] so the
     *  student can see where they stand without waiting for the next violation toast. 0 = unknown. */
    val appSwitchLimit: Int = 0,
    /** Which tier of lock task mode the system actually granted (AND-59), read back from
     *  `ActivityManager` rather than assumed from the `startLockTask()` call succeeding. */
    val lockTier: ExamLockTier = ExamLockTier.NONE,
    /** True once a simulated position was detected while reporting location (AND-59). Blocks the
     *  attempt client-side only: `POST .../location` takes latitude/longitude and nothing else, so
     *  there is no way to record the spoof server-side. */
    val isMockLocationBlocked: Boolean = false,
    /** The device-integrity signal that stopped this attempt (AND-64/AND-65) — an emulator or root
     *  the start gate somehow didn't see, debugging switched on mid-exam, a remote-control
     *  accessibility service appearing, an external display attached, a screen recording started.
     *  Client-side only, exactly like [isMockLocationBlocked]: CR-539's violation endpoint records
     *  evidence for the committee and deliberately never changes the attempt's status, so the
     *  attempt stays open server-side and "Selesai Ujian" stays available. */
    val integrityBlock: ExamIntegrityFinding? = null,
) {
    val currentQuestion: Question? get() = questions.getOrNull(currentIndex)
    val isUnscheduled: Boolean get() = !isLoading && error == null && deadline == null
    /** Answering/autosaving is blocked: time ran out, the attempt was already closed, or it's finalized. */
    val isLocked: Boolean
        get() = isTimeUp || isReadOnly || isSubmitting || isSubmitted || autosaveBlocked ||
            isAppSwitchLocked || isMockLocationBlocked || integrityBlock != null || attemptUnreachable
    /** "Selesai Ujian" stays tappable through every lock reason above except a submit already in
     *  flight or already finalized — a timed-out or autosave-blocked attempt still needs a way out.
     *  An integrity lock is excluded too: the attempt is already scored server-side and the runner
     *  is navigating away, so there is nothing left to submit. A mock-location block is *not*
     *  excluded: that one is client-side, so the attempt is still open server-side and the student
     *  needs a way to hand in what they had rather than being stranded until the deadline. The same
     *  goes for [integrityBlock], for the same reason. [attemptUnreachable] is excluded like the
     *  app-switch lock but for the opposite cause — there is no attempt left to submit to (AND-96). */
    val canFinish: Boolean
        get() = !isSubmitting && !isSubmitted && !isAppSwitchLocked && !attemptUnreachable
    /** Whether the lockdown (AND-59) should be in force right now: an integrity exam actually being
     *  sat. Released once the attempt is locked or finished — pinning is what makes the phone feel
     *  seized, so it comes off the moment answering is over. */
    val integrityActive: Boolean get() = enforceIntegrity && !isLoading && error == null && !isLocked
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

/**
 * Which tier of Android's lock task mode is actually in force (AND-59). The same `startLockTask()`
 * call yields either tier depending on whether a Device Policy Controller has allowlisted the app,
 * so it is read back from `ActivityManager.getLockTaskModeState()` rather than assumed — the
 * student is told what they actually have, never more.
 */
enum class ExamLockTier {
    /** Device-owner lock task: no prompt, and no user gesture leaves the app. */
    LOCKED,

    /** Plain screen pinning: the student can still leave with the system unpin gesture. */
    PINNED,

    /** Neither — the OEM refused pinning, or lock task isn't available on this device. */
    NONE,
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

    /** An integrity check stopped the attempt outright (AND-59, currently only a simulated
     *  location). The lock banner says the same thing, but the student may be scrolled past it —
     *  this makes the reason land the moment answering stops working. */
    data class ShowIntegrityBlocked(val message: String) : ExamRunnerEffect

    /** The attempt stopped being writable out from under the student (AND-96): reset away, or no
     *  longer theirs. Sends them back to the exam page with no attempt of their own, which is
     *  exactly the state the server now reports, so the CTA there reads "start" and — for a passcode
     *  exam — goes through the passcode step again rather than a resume that could not succeed.
     *  [message] is the mapped refusal, carried rather than re-worded on the screen so a reset and a
     *  lost roster place are not told to the student as the same event. */
    data class AttemptUnreachable(
        val examId: String,
        val displayStatus: ExamDisplayStatus,
        val message: String,
    ) : ExamRunnerEffect
}

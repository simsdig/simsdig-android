package com.android.feature.cbt.ui.examdetail

import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDetail
import com.android.feature.cbt.domain.model.ExamDisplayStatus

data class ExamDetailUiState(
    val isLoading: Boolean = true,
    /** Pull-to-refresh, as distinct from [isLoading]: the loaded exam stays on screen underneath. */
    val refreshing: Boolean = false,
    val error: String? = null,
    val exam: ExamDetail? = null,
    /** Carried over from the exam list nav args — known before [exam] loads, used for the CTA. */
    val displayStatus: ExamDisplayStatus = ExamDisplayStatus.NOT_STARTED,
    val attemptStatus: ExamAttemptStatus? = null,
    /** Also carried over from the list — null/blank when the student has no attempt yet. Only used
     *  to hand off to the result route's VIEW_RESULT action (AND-54). */
    val attemptId: String? = null,
    /** True while directly starting/resuming an attempt with no passcode step. */
    val starting: Boolean = false,
    val startError: String? = null,
    /** True specifically when [startError] is `CbtErrors.LOCATION_UNAVAILABLE` (AND-53) — a GPS
     *  fix couldn't be obtained even though permission was granted. Drives whether the action bar
     *  offers [com.android.feature.cbt.ui.components.LocationSettingsButton] alongside the error
     *  text, distinct from a plain permission denial (which already has its own "Buka Pengaturan"
     *  path via the rationale dialog). */
    val locationUnavailable: Boolean = false,
    /** True when [startError] is a device-integrity refusal the student can act on (AND-64/AND-65)
     *  — developer options still on, a remote-control service still enabled, a display still
     *  plugged in. Drives the "Cek ulang" button, which re-runs the check without restarting the
     *  app. An emulator or a rooted device is terminal for that device, so those don't get one. */
    val integrityRecheckable: Boolean = false,
) {
    /**
     * The primary CTA this exam currently offers, or null when nothing can be done yet.
     *
     * An IN_PROGRESS attempt on a FINISHED exam means the window closed before the student
     * submitted — the backend never auto-transitions a stuck attempt, it only stops accepting new
     * answers — so that combination is blocked rather than offered as RESUME.
     */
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

    /** Explains why there's no CTA yet, shown in place of the (absent) action button. */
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

/** One-off UI effects. User intents are plain public functions on the ViewModel. */
sealed interface ExamDetailEffect {
    /** [requireLocation] (AND-53) and [enforceIntegrity] (AND-64) are carried over from the
     *  already-loaded [ExamDetail] so the passcode screen never has to re-fetch it just to know
     *  whether to gate on location or on device integrity. */
    data class NavigateToPasscode(
        val examId: String,
        val requireLocation: Boolean,
        val enforceIntegrity: Boolean,
    ) : ExamDetailEffect
    data class NavigateToRunner(val examId: String, val attemptId: String) : ExamDetailEffect
    data class NavigateToResult(val examId: String, val attemptId: String, val locked: Boolean) : ExamDetailEffect

    /** Fired by [beginStart][com.android.feature.cbt.ui.examdetail.ExamDetailViewModel.onPrimaryAction]
     *  when the exam's `requireLocation` is true (AND-53); the screen triggers
     *  `rememberLocationPermissionRequester` in response and reports the outcome back via
     *  `onLocationPermissionGranted`/`onLocationPermissionDenied`. */
    data object RequestLocationPermission : ExamDetailEffect
}

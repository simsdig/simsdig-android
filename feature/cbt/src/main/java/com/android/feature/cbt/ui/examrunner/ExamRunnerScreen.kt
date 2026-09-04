package com.android.feature.cbt.ui.examrunner

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.cbt.domain.model.ExamCameraMode
import com.android.feature.cbt.navigation.CbtRoutes
import com.android.feature.cbt.ui.components.permission.LocationPermissionRequest
import com.android.feature.cbt.ui.examrunner.capture.ExamAudioCapture
import com.android.feature.cbt.ui.examrunner.capture.ExamCameraCapture
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel
import java.util.function.Consumer

/** Hides (or restores) both system bars. Immersive-sticky: a swipe from the edge still reveals
 *  them transiently — there's no public API for a normal app to block that swipe outright. */
private fun Activity.setExamFullscreen(enabled: Boolean) {
    val controller = WindowInsetsControllerCompat(window, window.decorView)
    WindowCompat.setDecorFitsSystemWindows(window, !enabled)
    if (enabled) {
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

/** Lock task mode, best-effort. The same call gives two very different things: with the app
 *  allowlisted by a Device Policy Controller it's a true lock with no way out, and without one it
 *  silently degrades to screen pinning, which the student leaves any time via the unpin gesture
 *  (long-press Back+Overview, or swipe-up-and-hold on gesture nav). Device owner can only be
 *  established on a freshly provisioned device, so BYOD student phones only ever reach the
 *  degraded tier — which is why [Activity.lockTaskTier] reads back what was actually granted
 *  instead of trusting this call, and why AND-51's onAppBackgrounded()/server-side lock remains
 *  the enforcement that can't be walked around. Swallows failures silently: some OEMs disable
 *  pinning outright, and the tier readout tells the student that far better than a mid-exam error. */
private fun Activity.setExamLockTask(enabled: Boolean) {
    try {
        if (enabled) startLockTask() else stopLockTask()
    } catch (_: IllegalArgumentException) {
        // stopLockTask() called while not pinned (e.g. the OEM silently refused startLockTask).
    } catch (_: SecurityException) {
        // Screen pinning disabled/unavailable on this device.
    }
}

/** What the system actually granted, as opposed to what [setExamLockTask] asked for. */
private fun Activity.lockTaskTier(): ExamLockTier {
    val manager = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return ExamLockTier.NONE
    return when (manager.lockTaskModeState) {
        ActivityManager.LOCK_TASK_MODE_LOCKED -> ExamLockTier.LOCKED
        ActivityManager.LOCK_TASK_MODE_PINNED -> ExamLockTier.PINNED
        else -> ExamLockTier.NONE
    }
}

/** `startLockTask()` resolves through the system — and on the pinning tier behind a user-facing
 *  confirmation — so the mode isn't readable the instant the call returns. Sample until it settles
 *  rather than reporting "no protection" that is merely early. */
private const val LOCK_TIER_PROBES = 6
private const val LOCK_TIER_PROBE_DELAY_MS = 500L

/** FLAG_SECURE: blocks screenshots and screen recording of this window specifically (also blacks
 *  it out in the Recents thumbnail and on non-secure displays/casting). This is a real, complete
 *  block — unlike fullscreen/lock task above, there's no user gesture that bypasses it. It cannot
 *  stop someone photographing the screen with a second device; no software fix exists for that. */
private fun Activity.setExamScreenCaptureBlocked(enabled: Boolean) {
    if (enabled) {
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
    } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}

/** Floating/overlay apps (chat heads, floating browsers) draw in a window type
 *  (TYPE_APPLICATION_OVERLAY) that a regular app has no authority to disable for other apps —
 *  that requires Device Owner + DevicePolicyManager, not feasible for BYOD student phones (same
 *  constraint as screen pinning above). The practical mitigation available to a normal app is
 *  rejecting touches while something else is drawn on top, so an overlay can't be used to
 *  tap-jack the exam UI beneath it — the floating bubble itself still shows, but interacting
 *  with our screen through it does nothing.
 *
 *  Kept as the pre-31 fallback for [setExamHideOverlayWindows] below, which does better. */
private fun Activity.setExamFilterObscuredTouches(enabled: Boolean) {
    window.decorView.filterTouchesWhenObscured = enabled
}

/** API 31+ finally lets an ordinary app hide other apps' overlay windows over its own, rather than
 *  only refusing touches through them (AND-65) — so the floating bubble that could relay a question
 *  to a helper isn't drawn at all while the attempt is live. Needs `HIDE_OVERLAY_WINDOWS`, declared
 *  in this module's manifest; below 31 [setExamFilterObscuredTouches] remains all there is. */
private fun Activity.setExamHideOverlayWindows(enabled: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        window.setHideOverlayWindows(enabled)
    }
}

/* The runner's two confirmations are the only dialogs a student meets mid-exam, and M3's defaults
 * pull `surfaceContainerHigh` — a tone this app's scheme never defines — so they arrived in baseline
 * Material colors next to the runner's own palette. These put them back on the design system. */

@Composable
private fun DialogTitle(text: String) {
    Text(
        text = text,
        fontFamily = CustomFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        color = TextPrimaryLight,
    )
}

@Composable
private fun DialogBody(text: String) {
    Text(text = text, fontFamily = CustomFontFamily, fontSize = 13.sp, color = TextSecondaryLight)
}

@Composable
private fun DialogAction(text: String, color: Color) {
    Text(text = text, fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold, color = color)
}

@Composable
fun ExamRunnerScreen(
    navController: NavController,
    examId: String,
    attemptId: String,
    modifier: Modifier = Modifier,
    viewModel: ExamRunnerViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showExitConfirm by remember { mutableStateOf(false) }
    var showFinishConfirm by remember { mutableStateOf(false) }
    val activity = LocalActivity.current

    // Location permission (AND-53) is asked for once here and gates nothing: CR-706 makes location
    // advisory on every surface, so this now behaves like the camera/mic proctoring further down —
    // granted, it feeds the five-minute position report; refused, the report simply skips its ticks
    // and the exam is sat exactly as any other. It used to hold the whole runner hostage and
    // navigate a refusing student back out.
    LocationPermissionRequest(onPermissionResult = {}) {
        LaunchedEffect(examId, attemptId) {
            viewModel.start(examId = examId, attemptId = attemptId)
        }

        // The whole lockdown hangs off the exam's own enforceIntegrity flag (AND-59): an exam
        // without it is sat like any other screen in the app, screenshots included. When it is on,
        // the restrictions apply only while an attempt is actually being sat — not during
        // loading/error, and released the instant it's locked or the student taps finish: pinning
        // is what makes the phone feel seized, so it comes off as soon as answering is over rather
        // than waiting for the server. The screen itself stays put — only the mode changes.
        val examActive = !uiState.isLoading && uiState.error == null && !uiState.isLocked
        val integrityActive = uiState.integrityActive
        // Bumped on every return to the foreground so the effect below re-arms: immersive mode and
        // pinning are both things the student can shed on the way out, and coming back to an exam
        // that quietly stopped enforcing either of them would be the worst of both worlds.
        var resumeTick by remember { mutableIntStateOf(0) }
        LaunchedEffect(integrityActive, resumeTick) {
            activity?.setExamFullscreen(integrityActive)
            activity?.setExamLockTask(integrityActive)
            activity?.setExamScreenCaptureBlocked(integrityActive)
            activity?.setExamFilterObscuredTouches(integrityActive)
            activity?.setExamHideOverlayWindows(integrityActive)

            if (!integrityActive) {
                viewModel.onLockTierChanged(ExamLockTier.NONE)
                return@LaunchedEffect
            }
            for (probe in 0 until LOCK_TIER_PROBES) {
                if (probe > 0) delay(LOCK_TIER_PROBE_DELAY_MS)
                val tier = activity?.lockTaskTier() ?: ExamLockTier.NONE
                viewModel.onLockTierChanged(tier)
                if (tier != ExamLockTier.NONE) break
            }
        }
        DisposableEffect(Unit) {
            onDispose {
                activity?.setExamFullscreen(false)
                activity?.setExamLockTask(false)
                activity?.setExamScreenCaptureBlocked(false)
                activity?.setExamFilterObscuredTouches(false)
                activity?.setExamHideOverlayWindows(false)
            }
        }

        // Screen-recording detection (AND-65), API 35+ only and window-bound, which is why it sits
        // here rather than in DeviceIntegrityChecker with the rest of the monitoring. Below 35 no
        // detection is possible at all and FLAG_SECURE above stays the only defence — it does black
        // the recording out, so what's added here is the *knowing*, and with it the evidence row.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            DisposableEffect(integrityActive, activity) {
                val windowManager = activity?.windowManager
                if (!integrityActive || windowManager == null) return@DisposableEffect onDispose {}

                val callback = Consumer<Int> { state ->
                    if (state == WindowManager.SCREEN_RECORDING_STATE_VISIBLE) {
                        viewModel.onScreenRecordingDetected()
                    }
                }
                // Swallowed the same way setExamLockTask swallows its own: a device that refuses
                // the callback should cost the student nothing.
                val registered = runCatching {
                    windowManager.addScreenRecordingCallback(activity.mainExecutor, callback)
                }.isSuccess

                onDispose {
                    if (registered) runCatching { windowManager.removeScreenRecordingCallback(callback) }
                }
            }
        }

        // Webcam/microphone proctoring capture (AND-52) — both headless (no preview UI), gated the
        // same way the lock-down effects above are. Camera additionally requires the exam's own
        // cameraMode to allow it; microphone capture is independent of cameraMode, gated purely by the
        // committee's mute/unmute toggle polled into uiState.micUnmuted.
        ExamCameraCapture(
            active = examActive && uiState.cameraMode != ExamCameraMode.OFF,
            onFrameCaptured = viewModel::onCameraFrameCaptured,
        )
        ExamAudioCapture(
            active = examActive,
            micUnmuted = uiState.micUnmuted,
            onChunkCaptured = viewModel::onAudioChunkCaptured,
        )

        // The runner is the sole foreground destination while an attempt is being sat (the exit/finish
        // dialogs above are the only other UI, and both stay on this same screen), so an ON_STOP here
        // means the student actually left the app (AND-51) rather than just navigated in-graph —
        // unless the Activity is being recreated for a configuration change (SG-30): Android 16 no
        // longer honours the portrait lock on sw600dp+ displays, so a rotation or a window resize
        // stops this owner too. `isChangingConfigurations` is the platform's flag for exactly that
        // recreation, and it has to be read on the Activity at the moment ON_STOP arrives: the owner
        // here is the NavBackStackEntry, which has no such flag of its own. A null Activity is treated
        // as a departure, since under-reporting is the worse way to be wrong.
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner, activity) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded(
                        isChangingConfigurations = activity?.isChangingConfigurations == true,
                    )
                    // Closes the "one violation per leave" window (AND-59) and re-arms the lockdown
                    // (see resumeTick): a student who used the unpin gesture to leave comes back to
                    // an unpinned app, and the on-screen claim has to follow that either way.
                    Lifecycle.Event.ON_START -> {
                        viewModel.onAppForegrounded()
                        resumeTick++
                    }

                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        LaunchedEffect(Unit) {
            viewModel.effect.collectLatest { effect ->
                when (effect) {
                    is ExamRunnerEffect.NavigateToResult -> {
                        showFinishConfirm = false
                        // Clears Detail/Start too, not just Runner — their exam/attempt status is now
                        // stale, so backing out of the result screen should land straight on the list
                        // (which refreshes itself on resume) rather than through screens showing old data.
                        navController.navigate(CbtRoutes.examResult(effect.examId, effect.attemptId, effect.locked)) {
                            popUpTo(CbtRoutes.EXAM_LIST) { inclusive = false }
                        }
                    }

                    is ExamRunnerEffect.AttemptUnreachable -> {
                        showFinishConfirm = false
                        // The mapped refusal verbatim, code suffix included (AND-95): "reset by the
                        // committee" and "no longer on this exam" send the student to different
                        // people, so the screen must not flatten them into one sentence.
                        ToastManager.showToast(
                            message = effect.message,
                            type = ToastType.WARNING,
                            durationMs = 8000L,
                            vibrate = true,
                        )
                        // Back to the exam's own page with no attempt of its own — which is what the
                        // server now reports, so the CTA reads "Mulai Ujian" and a passcode exam asks
                        // for the passcode again. Clears Detail/Start on the way, exactly as the
                        // result navigation does: their carried-over attempt id points at a row that
                        // no longer exists.
                        navController.navigate(
                            CbtRoutes.examDetail(
                                examId = effect.examId,
                                displayStatus = effect.displayStatus,
                                attemptStatus = null,
                                attemptId = null,
                            )
                        ) {
                            popUpTo(CbtRoutes.EXAM_LIST) { inclusive = false }
                        }
                    }

                    is ExamRunnerEffect.ShowIntegrityBlocked ->
                        // Longer still than the warning below, and an error rather than a warning:
                        // this one ends the attempt instead of counting against it.
                        ToastManager.showToast(
                            message = effect.message,
                            type = ToastType.ERROR,
                            durationMs = 8000L,
                            vibrate = true,
                        )

                    is ExamRunnerEffect.ShowAppSwitchWarning ->
                        // Longer duration + a buzz: this needs to register even if the student's eyes
                        // are on the question rather than the toast, unlike routine confirmations.
                        ToastManager.showToast(
                            message = effect.message,
                            type = ToastType.WARNING,
                            durationMs = 5000L,
                            vibrate = true,
                        )
                }
            }
        }

        // A live exam is easy to back out of by accident (system gesture/button); confirm first rather
        // than silently leaving the countdown running unattended. A locked/errored attempt has nothing
        // left to lose, so back out immediately.
        val guardExit = !uiState.isLoading && uiState.error == null && !uiState.isLocked
        BackHandler(enabled = guardExit) { showExitConfirm = true }

        if (showExitConfirm) {
            AlertDialog(
                onDismissRequest = { showExitConfirm = false },
                containerColor = BackgroundPaperLight,
                shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
                title = { DialogTitle("Keluar dari ujian?") },
                text = { DialogBody("Kamu masih bisa melanjutkan ujian ini nanti sebelum waktu habis.") },
                confirmButton = {
                    TextButton(onClick = {
                        showExitConfirm = false
                        navController.popBackStack()
                    }) { DialogAction(text = "Keluar", color = Error) }
                },
                dismissButton = {
                    TextButton(onClick = { showExitConfirm = false }) {
                        DialogAction(text = "Batal", color = TextSecondaryLight)
                    }
                },
            )
        }

        if (showFinishConfirm) {
            val unanswered = uiState.unansweredCount
            AlertDialog(
                onDismissRequest = { if (!uiState.isSubmitting) showFinishConfirm = false },
                containerColor = BackgroundPaperLight,
                shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
                title = { DialogTitle("Selesaikan ujian?") },
                text = {
                    Column {
                        DialogBody(
                            if (unanswered > 0) {
                                "Masih ada $unanswered soal yang belum kamu jawab. Setelah diselesaikan, jawaban tidak bisa diubah lagi."
                            } else {
                                "Semua soal sudah kamu jawab. Setelah diselesaikan, jawaban tidak bisa diubah lagi."
                            },
                        )
                        if (uiState.submitError != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = uiState.submitError.orEmpty(),
                                color = Error,
                                fontFamily = CustomFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = viewModel::submit, enabled = !uiState.isSubmitting) {
                        if (uiState.isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Primary,
                            )
                        } else {
                            DialogAction(
                                text = if (uiState.submitError != null) "Coba lagi" else "Ya, selesaikan",
                                color = Primary,
                            )
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showFinishConfirm = false }, enabled = !uiState.isSubmitting) {
                        DialogAction(text = "Batal", color = TextSecondaryLight)
                    }
                },
            )
        }

        ExamRunnerContent(
            uiState = uiState,
            onBack = { if (guardExit) showExitConfirm = true else navController.popBackStack() },
            onRetry = viewModel::retry,
            onJumpToQuestion = viewModel::goToQuestion,
            onPrevious = viewModel::previousQuestion,
            onNext = viewModel::nextQuestion,
            onFinish = { showFinishConfirm = true },
            onResponseChange = viewModel::selectAnswer,
            modifier = modifier,
        )
    }
}

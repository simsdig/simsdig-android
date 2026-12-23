package com.android.feature.cbt.ui.examrunner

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.assessment.integrity.AppLeaveObserver
import com.android.core.assessment.integrity.AssessmentLockdownEffect
import com.android.core.assessment.integrity.dialogText
import com.android.core.assessment.ui.SplitScreenGuard
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.cbt.navigation.CbtRoutes
import com.android.feature.cbt.navigation.popExamSitting
import com.android.feature.cbt.ui.components.openDeveloperOptions
import com.android.feature.cbt.ui.components.permission.LocationPermissionRequest
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel
import java.util.function.Consumer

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
    val context = LocalContext.current

    // Location is advisory (AND-53, CR-706): a refusal must not block or exit the exam.
    LocationPermissionRequest(onPermissionResult = {}) {
        LaunchedEffect(examId, attemptId) {
            viewModel.start(examId = examId, attemptId = attemptId)
        }

        // Lockdown only while an attempt is being sat, and only if enforceIntegrity (AND-59). Release it the instant answering ends, not when the server answers.
        val integrityActive = uiState.integrityActive
        AssessmentLockdownEffect(
            active = integrityActive,
            onLockTier = viewModel::onLockTierChanged,
            lockTaskRequest = uiState.lockTaskRequest,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            DisposableEffect(integrityActive, activity) {
                val windowManager = activity?.windowManager
                if (!integrityActive || windowManager == null) return@DisposableEffect onDispose {}

                val callback = Consumer<Int> { state ->
                    if (state == WindowManager.SCREEN_RECORDING_STATE_VISIBLE) {
                        viewModel.onScreenRecordingDetected()
                    }
                }
                val registered = runCatching {
                    windowManager.addScreenRecordingCallback(activity.mainExecutor, callback)
                }.isSuccess

                onDispose {
                    if (registered) runCatching { windowManager.removeScreenRecordingCallback(callback) }
                }
            }
        }

        // The runner is the only foreground screen, so ON_STOP means the student left the app (AND-51).
        // ON_START closes the one-violation-per-leave window (AND-59).
        AppLeaveObserver(
            onLeave = viewModel::onAppBackgrounded,
            onReturn = viewModel::onAppForegrounded,
            onPause = viewModel::onAppPaused,
            onResume = viewModel::onAppResumed,
        )

        LaunchedEffect(Unit) {
            viewModel.effect.collectLatest { effect ->
                when (effect) {
                    is ExamRunnerEffect.NavigateToResult -> {
                        showFinishConfirm = false
                        showExitConfirm = false
                        navController.navigate(CbtRoutes.examResult(effect.examId, effect.attemptId, effect.locked)) {
                            popExamSitting(navController)
                        }
                    }

                    is ExamRunnerEffect.NavigateToProof -> {
                        showFinishConfirm = false
                        showExitConfirm = false
                        navController.navigate(CbtRoutes.examProof(effect.examId, effect.attemptId)) {
                            popExamSitting(navController)
                        }
                    }

                    is ExamRunnerEffect.AttemptUnreachable -> {
                        showFinishConfirm = false
                        showExitConfirm = false
                        ToastManager.showToast(
                            message = effect.message,
                            type = ToastType.WARNING,
                            durationMs = 8000L,
                            vibrate = true,
                        )
                        navController.navigate(
                            CbtRoutes.examDetail(
                                examId = effect.examId,
                                displayStatus = effect.displayStatus,
                                attemptStatus = null,
                                attemptId = null,
                            )
                        ) {
                            popExamSitting(navController)
                        }
                    }

                    is ExamRunnerEffect.ShowIntegrityBlocked ->
                        ToastManager.showToast(
                            message = effect.message,
                            type = ToastType.ERROR,
                            durationMs = 8000L,
                            vibrate = true,
                        )

                    is ExamRunnerEffect.ShowUnpinnedWarning ->
                        ToastManager.showToast(
                            message = effect.message,
                            type = ToastType.WARNING,
                            durationMs = 5000L,
                            vibrate = true,
                        )

                    is ExamRunnerEffect.ShowIntegrityCleared ->
                        ToastManager.showToast(message = effect.message, type = ToastType.SUCCESS)

                    is ExamRunnerEffect.ShowAnswersRefused ->
                        ToastManager.showToast(message = effect.message, type = ToastType.WARNING, durationMs = 5000L)

                    is ExamRunnerEffect.ShowAppSwitchWarning ->
                        ToastManager.showToast(
                            message = effect.message,
                            type = ToastType.WARNING,
                            durationMs = 5000L,
                            vibrate = true,
                        )

                    ExamRunnerEffect.Leave -> navController.popBackStack()

                    ExamRunnerEffect.ConfirmLeave -> showExitConfirm = true

                    is ExamRunnerEffect.ShowLeaveFailed ->
                        ToastManager.showToast(message = effect.message, type = ToastType.ERROR)
                }
            }
        }

        val guardExit = uiState.isLive || uiState.isHandInPending
        BackHandler(enabled = guardExit) { showExitConfirm = true }
        // Popping would cancel the submit in flight. Once the time is up it may take minutes, so the student is asked.
        BackHandler(enabled = uiState.isSubmitting && !uiState.isHandInPending) {}

        // Stays up while a strict back-out is being reported (SG-273).
        if (showExitConfirm || uiState.isLeaving) {
            AlertDialog(
                onDismissRequest = { if (!uiState.isLeaving) showExitConfirm = false },
                containerColor = BackgroundPaperLight,
                shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
                title = { DialogTitle("Keluar dari ujian?") },
                text = {
                    DialogBody(
                        if (uiState.isHandInPending) {
                            "Ujian belum terkumpul. Kalau keluar sekarang, aplikasi berhenti mencoba dan jawaban " +
                                "yang belum terkirim bisa hilang."
                        } else {
                            uiState.leaveDialogCost.dialogText(
                                noun = "ujian",
                                freeText = "Kamu masih bisa melanjutkan ujian ini nanti sebelum waktu habis.",
                            )
                        },
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showExitConfirm = false
                            viewModel.leave()
                        },
                        enabled = !uiState.isLeaving,
                    ) {
                        if (uiState.isLeaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Error,
                            )
                        } else {
                            DialogAction(text = "Keluar", color = Error)
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showExitConfirm = false }, enabled = !uiState.isLeaving) {
                        DialogAction(text = "Batal", color = TextSecondaryLight)
                    }
                },
            )
        }

        if (showFinishConfirm && !uiState.isTimeUp) {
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
                        uiState.unsavedPickNote?.let { note ->
                            Spacer(Modifier.height(8.dp))
                            DialogBody(note)
                        }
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

        val onBack: () -> Unit = {
            when {
                guardExit -> showExitConfirm = true
                !uiState.isSubmitting -> navController.popBackStack()
            }
        }
        SplitScreenGuard(active = integrityActive, noun = "Ujian", onLeave = onBack, modifier = modifier) {
            ExamRunnerContent(
                uiState = uiState,
                onBack = onBack,
                onRetry = viewModel::retry,
                onJumpToQuestion = viewModel::goToQuestion,
                onPrevious = viewModel::previousQuestion,
                onNext = viewModel::nextQuestion,
                // Nothing is left to confirm once the time is up.
                onFinish = { if (uiState.isTimeUp) viewModel.submit() else showFinishConfirm = true },
                onRetryHandIn = viewModel::submit,
                onResponseChange = viewModel::selectAnswer,
                onRequestPin = viewModel::requestPin,
                onContinueWithoutPin = viewModel::continueWithoutPin,
                onOpenDeveloperOptions = { openDeveloperOptions(context) },
            )
        }
    }
}

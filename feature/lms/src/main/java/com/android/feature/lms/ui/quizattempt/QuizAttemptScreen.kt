package com.android.feature.lms.ui.quizattempt

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.assessment.integrity.AppLeaveObserver
import com.android.core.assessment.integrity.AssessmentLockdownEffect
import com.android.core.assessment.ui.SplitScreenGuard
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.lms.ui.quizdetail.REFRESH_KEY
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun QuizAttemptScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    quizId: String? = null,
    attemptId: String? = null,
    viewModel: QuizAttemptViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showLeaveConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(quizId, attemptId) {
        viewModel.start(quizId = quizId, attemptId = attemptId)
    }

    fun leave() {
        viewModel.onLeavingScreen()
        navController.previousBackStackEntry?.savedStateHandle?.set(REFRESH_KEY, true)
        navController.popBackStack()
    }

    // Leaving keeps the attempt IN_PROGRESS and the clock running, hence the confirmation.
    fun requestLeave() {
        if (uiState.isFinished || uiState.questions.isEmpty()) leave() else showLeaveConfirm = true
    }

    BackHandler(enabled = true) { requestLeave() }

    // Strict quiz (SG-253): the same lockdown the exam runner holds.
    AssessmentLockdownEffect(active = uiState.integrityActive, lockTaskRequest = uiState.lockTaskRequest)
    AppLeaveObserver(onLeave = viewModel::onAppBackgrounded, onReturn = viewModel::onAppForegrounded)

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                QuizAttemptEffect.NavigateBack -> requestLeave()
                is QuizAttemptEffect.ShowToast -> ToastManager.showToast(effect.message)
                is QuizAttemptEffect.ShowAppSwitchWarning -> ToastManager.showToast(
                    message = effect.message,
                    type = ToastType.WARNING,
                    durationMs = 5000L,
                    vibrate = true,
                )
            }
        }
    }

    // Split screen keeps the attempt started, so the observers above never see the other app (SG-272).
    SplitScreenGuard(
        active = uiState.integrityActive,
        noun = "Kuis",
        onLeave = { requestLeave() },
        modifier = modifier,
    ) {
        QuizAttemptContent(
            uiState = uiState,
            onBack = { requestLeave() },
            onAnswerChange = viewModel::onAnswerChange,
            onToggleFlag = viewModel::toggleFlag,
            onSubmit = viewModel::submit,
            onRetry = viewModel::retry,
        )
    }

    if (showLeaveConfirm) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            title = { Text("Keluar dari kuis?") },
            text = {
                Text(
                    "Jawaban yang sudah tersimpan tidak hilang dan kamu bisa melanjutkan nanti, " +
                        "tapi waktu pengerjaan tetap berjalan.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLeaveConfirm = false
                        leave()
                    },
                ) { Text("Keluar") }
            },
            dismissButton = { TextButton(onClick = { showLeaveConfirm = false }) { Text("Batal") } },
        )
    }
}

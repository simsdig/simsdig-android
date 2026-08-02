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
import com.android.core.designsystem.components.toast.ToastManager
import com.android.feature.lms.ui.quizdetail.REFRESH_KEY
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

/**
 * Hosts both quiz-session modes on one route pair: pass [quizId] to take (start or resume) a quiz,
 * or [attemptId] to review a finished attempt read-only.
 */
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
        // Tell the detail screen its attempt list is stale — a resumed or just-submitted attempt
        // changes the CTA it renders.
        navController.previousBackStackEntry?.savedStateHandle?.set(REFRESH_KEY, true)
        navController.popBackStack()
    }

    // Leaving mid-attempt does not discard anything (autosave already persisted it and the attempt
    // stays IN_PROGRESS server-side), but it is worth one confirmation — the clock keeps running.
    fun requestLeave() {
        if (uiState.isFinished || uiState.questions.isEmpty()) leave() else showLeaveConfirm = true
    }

    BackHandler(enabled = true) { requestLeave() }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                QuizAttemptEffect.NavigateBack -> requestLeave()
                is QuizAttemptEffect.ShowToast -> ToastManager.showToast(effect.message)
            }
        }
    }

    QuizAttemptContent(
        uiState = uiState,
        onBack = { requestLeave() },
        onAnswerChange = viewModel::onAnswerChange,
        onToggleFlag = viewModel::toggleFlag,
        onSubmit = viewModel::submit,
        onRetry = viewModel::retry,
        modifier = modifier,
    )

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

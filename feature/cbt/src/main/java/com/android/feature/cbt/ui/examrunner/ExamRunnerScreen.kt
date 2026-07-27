package com.android.feature.cbt.ui.examrunner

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
import com.android.feature.cbt.navigation.CbtRoutes
import org.koin.androidx.compose.koinViewModel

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

    LaunchedEffect(examId, attemptId) {
        viewModel.start(examId = examId, attemptId = attemptId)
    }

    // A live exam is easy to back out of by accident (system gesture/button); confirm first rather
    // than silently leaving the countdown running unattended. A locked/errored attempt has nothing
    // left to lose, so back out immediately.
    val guardExit = !uiState.isLoading && uiState.error == null && !uiState.isLocked
    BackHandler(enabled = guardExit) { showExitConfirm = true }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Keluar dari ujian?") },
            text = { Text("Kamu masih bisa melanjutkan ujian ini nanti sebelum waktu habis.") },
            confirmButton = {
                TextButton(onClick = {
                    showExitConfirm = false
                    navController.popBackStack()
                }) { Text("Keluar") }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) { Text("Batal") }
            },
        )
    }

    if (showFinishConfirm) {
        val unanswered = uiState.unansweredCount
        AlertDialog(
            onDismissRequest = { showFinishConfirm = false },
            title = { Text("Selesaikan ujian?") },
            text = {
                Text(
                    if (unanswered > 0) {
                        "Masih ada $unanswered soal yang belum kamu jawab. Setelah diselesaikan, jawaban tidak bisa diubah lagi."
                    } else {
                        "Semua soal sudah kamu jawab. Setelah diselesaikan, jawaban tidak bisa diubah lagi."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showFinishConfirm = false
                    viewModel.finish()
                    navController.navigate(CbtRoutes.examResult(examId)) {
                        popUpTo(CbtRoutes.EXAM_RUNNER) { inclusive = true }
                    }
                }) { Text("Ya, selesaikan") }
            },
            dismissButton = {
                TextButton(onClick = { showFinishConfirm = false }) { Text("Batal") }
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

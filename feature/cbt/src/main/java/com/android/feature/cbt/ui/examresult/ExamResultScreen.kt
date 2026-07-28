package com.android.feature.cbt.ui.examresult

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import org.koin.androidx.compose.koinViewModel

@Composable
fun ExamResultScreen(
    navController: NavController,
    examId: String,
    attemptId: String,
    locked: Boolean,
    modifier: Modifier = Modifier,
    viewModel: ExamResultViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(examId, attemptId, locked) {
        viewModel.start(examId = examId, attemptId = attemptId, locked = locked)
    }

    ExamResultContent(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

package com.android.feature.cbt.ui.examstart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.cbt.navigation.CbtRoutes
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun ExamStartScreen(
    navController: NavController,
    examId: String,
    modifier: Modifier = Modifier,
    viewModel: ExamStartViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(examId) {
        viewModel.start(examId = examId)
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is ExamStartEffect.NavigateToRunner -> navController.navigate(
                    CbtRoutes.examRunner(effect.examId, effect.attemptId)
                ) {
                    // Bound now — back from the runner (stub) goes to the list, never back through
                    // the passcode or detail screens.
                    popUpTo(CbtRoutes.EXAM_LIST) { inclusive = false }
                }
            }
        }
    }

    ExamStartContent(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onPasscodeChange = viewModel::onPasscodeChange,
        onSubmit = viewModel::submit,
        modifier = modifier,
    )
}

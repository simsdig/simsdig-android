package com.android.feature.cbt.ui.examproof

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavController
import com.android.feature.cbt.navigation.CbtRoutes
import org.koin.androidx.compose.koinViewModel

@Composable
fun ExamProofScreen(
    navController: NavController,
    examId: String,
    attemptId: String,
    fromDetail: Boolean,
    modifier: Modifier = Modifier,
    viewModel: ExamProofViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(examId, attemptId) {
        viewModel.start(examId = examId, attemptId = attemptId)
    }

    // dropUnlessResumed: a second tap while the first navigation runs must not push another list or pop the detail.
    val goToList = dropUnlessResumed {
        if (!navController.popBackStack(CbtRoutes.EXAM_LIST, inclusive = false)) {
            navController.navigate(CbtRoutes.EXAM_LIST) {
                popUpTo(CbtRoutes.EXAM_PROOF) { inclusive = true }
            }
        }
    }
    // Back from a proof opened right after the hand-in must not return to the runner.
    val onBack: () -> Unit = if (fromDetail) dropUnlessResumed { navController.popBackStack() } else goToList
    val viewResult = dropUnlessResumed { navController.navigate(CbtRoutes.examResult(examId, attemptId)) }

    BackHandler(onBack = onBack)

    LaunchedEffect(uiState.lockedOut) {
        if (uiState.lockedOut) {
            navController.navigate(CbtRoutes.examResult(examId, attemptId, locked = true)) {
                popUpTo(CbtRoutes.EXAM_PROOF) { inclusive = true }
            }
        }
    }

    ExamProofContent(
        uiState = uiState,
        onBack = onBack,
        onRetry = viewModel::retry,
        onViewResult = viewResult,
        onBackToList = goToList,
        modifier = modifier,
    )
}

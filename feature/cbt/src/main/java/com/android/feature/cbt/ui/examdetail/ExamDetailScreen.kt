package com.android.feature.cbt.ui.examdetail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.navigation.CbtRoutes
import com.android.feature.cbt.ui.components.permission.rememberLocationPermissionRequester
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun ExamDetailScreen(
    navController: NavController,
    examId: String,
    displayStatus: ExamDisplayStatus,
    attemptStatus: ExamAttemptStatus?,
    attemptId: String?,
    modifier: Modifier = Modifier,
    viewModel: ExamDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Asked as soon as a requireLocation exam has loaded, not when the student taps start (AND-53,
    // reshaped by CR-706). Nothing waits on the answer any more — the point is only that a
    // permission never requested can never be granted, and asking here leaves the rationale and
    // "Buka Pengaturan" dialogs somewhere they can actually be read.
    val requestLocationPermission = rememberLocationPermissionRequester(onPermissionGranted = {})
    val requireLocation = uiState.exam?.requireLocation == true
    LaunchedEffect(requireLocation) {
        if (requireLocation) requestLocationPermission()
    }

    LaunchedEffect(examId, displayStatus, attemptStatus, attemptId) {
        viewModel.start(
            examId = examId,
            displayStatus = displayStatus,
            attemptStatus = attemptStatus,
            attemptId = attemptId,
        )
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is ExamDetailEffect.NavigateToPasscode -> navController.navigate(
                    CbtRoutes.examStart(effect.examId, effect.requireLocation, effect.enforceIntegrity)
                )

                is ExamDetailEffect.NavigateToRunner -> navController.navigate(
                    CbtRoutes.examRunner(effect.examId, effect.attemptId)
                ) {
                    // Bound now — back from the runner (stub) goes to the list, never back through
                    // this detail screen.
                    popUpTo(CbtRoutes.EXAM_LIST) { inclusive = false }
                }

                is ExamDetailEffect.NavigateToResult ->
                    navController.navigate(CbtRoutes.examResult(effect.examId, effect.attemptId, effect.locked))
            }
        }
    }

    ExamDetailContent(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onRetry = viewModel::retry,
        onRefresh = viewModel::refresh,
        onPrimaryAction = viewModel::onPrimaryAction,
        onRecheckIntegrity = viewModel::recheckIntegrity,
        modifier = modifier,
    )
}

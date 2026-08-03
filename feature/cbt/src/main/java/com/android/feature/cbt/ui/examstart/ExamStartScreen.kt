package com.android.feature.cbt.ui.examstart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.cbt.navigation.CbtRoutes
import com.android.feature.cbt.ui.components.permission.rememberLocationPermissionRequester
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun ExamStartScreen(
    navController: NavController,
    examId: String,
    requireLocation: Boolean,
    enforceIntegrity: Boolean,
    modifier: Modifier = Modifier,
    viewModel: ExamStartViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // AND-53: only triggered when requireLocation is true (ExamStartEffect.RequestLocationPermission).
    val requestLocationPermission = rememberLocationPermissionRequester(
        onPermissionGranted = viewModel::onLocationPermissionGranted,
        onPermissionDenied = viewModel::onLocationPermissionDenied,
        onPermanentlyDenied = viewModel::onLocationPermissionDenied,
    )

    LaunchedEffect(examId, requireLocation, enforceIntegrity) {
        viewModel.start(
            examId = examId,
            requireLocation = requireLocation,
            enforceIntegrity = enforceIntegrity,
        )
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

                ExamStartEffect.RequestLocationPermission -> requestLocationPermission()
            }
        }
    }

    ExamStartContent(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onPasscodeChange = viewModel::onPasscodeChange,
        onSubmit = viewModel::submit,
        onRecheckIntegrity = viewModel::recheckIntegrity,
        modifier = modifier,
    )
}

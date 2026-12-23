package com.android.feature.cbt.ui.examdetail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.navigation.CbtRoutes
import com.android.feature.cbt.ui.components.openDeveloperOptions
import com.android.core.assessment.location.rememberLocationAccess
import com.android.core.assessment.location.rememberLocationPermissionRequester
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
    val context = LocalContext.current

    val locationAccess = rememberLocationAccess()
    val requestLocationPermission = rememberLocationPermissionRequester(
        noun = "Ujian",
        supervisor = "pengawas",
        onPermissionGranted = locationAccess::refresh,
    )
    val requireLocation = uiState.exam?.requireLocation == true
    LaunchedEffect(requireLocation) {
        if (requireLocation) requestLocationPermission()
    }
    LaunchedEffect(locationAccess.value) { viewModel.onLocationAccessChange(locationAccess.value) }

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
                    CbtRoutes.examStart(effect.examId, effect.requireLocation, effect.enforceIntegrity, effect.resume)
                ) {
                    // A double tap sends the same route twice; single top keeps it to one code screen.
                    launchSingleTop = true
                }

                is ExamDetailEffect.NavigateToRunner -> navController.navigate(
                    CbtRoutes.examRunner(effect.examId, effect.attemptId)
                ) {
                    popUpTo(CbtRoutes.EXAM_LIST) { inclusive = false }
                }

                is ExamDetailEffect.NavigateToProof ->
                    navController.navigate(CbtRoutes.examProof(effect.examId, effect.attemptId, fromDetail = true)) {
                        launchSingleTop = true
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
        onViewProof = viewModel::onViewProof,
        onRecheckIntegrity = viewModel::recheckIntegrity,
        onOpenDeveloperOptions = { openDeveloperOptions(context) },
        onGrantLocationPermission = requestLocationPermission,
        modifier = modifier,
    )
}

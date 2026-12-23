package com.android.feature.cbt.ui.examstart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.cbt.navigation.CbtRoutes
import com.android.feature.cbt.ui.components.openDeveloperOptions
import com.android.core.assessment.location.rememberLocationAccess
import com.android.core.assessment.location.rememberLocationPermissionRequester
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun ExamStartScreen(
    navController: NavController,
    examId: String,
    requireLocation: Boolean,
    enforceIntegrity: Boolean,
    resume: Boolean,
    modifier: Modifier = Modifier,
    viewModel: ExamStartViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val locationAccess = rememberLocationAccess()
    val requestLocationPermission = rememberLocationPermissionRequester(
        noun = "Ujian",
        supervisor = "pengawas",
        onPermissionGranted = locationAccess::refresh,
    )
    LaunchedEffect(locationAccess.value) { viewModel.onLocationAccessChange(locationAccess.value) }

    LaunchedEffect(examId, requireLocation, enforceIntegrity, resume) {
        viewModel.start(
            examId = examId,
            requireLocation = requireLocation,
            enforceIntegrity = enforceIntegrity,
            resume = resume,
        )
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is ExamStartEffect.NavigateToRunner -> navController.navigate(
                    CbtRoutes.examRunner(effect.examId, effect.attemptId)
                ) {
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
        onRecheckIntegrity = viewModel::recheckIntegrity,
        onOpenDeveloperOptions = { openDeveloperOptions(context) },
        onGrantLocationPermission = requestLocationPermission,
        modifier = modifier,
    )
}

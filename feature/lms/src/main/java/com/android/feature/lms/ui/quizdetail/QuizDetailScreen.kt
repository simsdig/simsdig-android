package com.android.feature.lms.ui.quizdetail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.assessment.location.rememberLocationAccess
import com.android.core.assessment.location.rememberLocationPermissionRequester
import com.android.feature.lms.navigation.LmsRoutes
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun QuizDetailScreen(
    navController: NavController,
    quizId: String,
    // This destination's own handle, not `currentBackStackEntry`'s, which is still the attempt screen
    // while a predictive back gesture runs.
    resultHandle: SavedStateHandle,
    modifier: Modifier = Modifier,
    viewModel: QuizDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(quizId) {
        viewModel.load(quizId)
    }

    val locationAccess = rememberLocationAccess()
    val requestLocationPermission = rememberLocationPermissionRequester(
        noun = "Kuis",
        supervisor = "guru",
        onPermissionGranted = locationAccess::refresh,
    )
    LaunchedEffect(uiState.asksLocation) {
        if (uiState.asksLocation) requestLocationPermission()
    }
    LaunchedEffect(locationAccess.value) { viewModel.onLocationAccessChange(locationAccess.value) }

    val refreshNeeded by resultHandle.getStateFlow(REFRESH_KEY, false).collectAsStateWithLifecycle()

    LaunchedEffect(refreshNeeded) {
        if (refreshNeeded) {
            viewModel.refresh()
            resultHandle[REFRESH_KEY] = false
        }
    }

    LaunchedEffect(uiState.isUnavailable) {
        if (uiState.isUnavailable) {
            navController.previousBackStackEntry?.savedStateHandle?.set(LmsRoutes.RESULT_CLASSWORK_CHANGED, true)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is QuizDetailEffect.NavigateToTaking ->
                    navController.navigate(LmsRoutes.quizAttempt(effect.quizId)) {
                        // A double tap sends the same route twice; a second attempt screen would count its own leave.
                        launchSingleTop = true
                    }

                is QuizDetailEffect.NavigateToAttemptResult ->
                    navController.navigate(LmsRoutes.quizAttemptResult(effect.attemptId)) { launchSingleTop = true }

                QuizDetailEffect.NavigateBack -> navController.popBackStack()
            }
        }
    }

    QuizDetailContent(
        uiState = uiState,
        onBack = viewModel::back,
        onStart = viewModel::startOrResume,
        onOpenAttempt = viewModel::openAttempt,
        onRetry = viewModel::retry,
        onRefresh = viewModel::refresh,
        onPasscodeChange = viewModel::onPasscodeChange,
        onSubmitPasscode = viewModel::submitPasscode,
        onDismissPasscode = viewModel::dismissPasscodePrompt,
        onGrantLocationPermission = requestLocationPermission,
        onRetryLocation = viewModel::retryLocation,
        modifier = modifier,
    )
}

internal const val REFRESH_KEY = "lms.quiz.refreshAttempts"

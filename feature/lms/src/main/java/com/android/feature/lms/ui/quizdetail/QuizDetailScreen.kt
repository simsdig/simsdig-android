package com.android.feature.lms.ui.quizdetail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.lms.navigation.LmsRoutes
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun QuizDetailScreen(
    navController: NavController,
    quizId: String,
    modifier: Modifier = Modifier,
    viewModel: QuizDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(quizId) {
        viewModel.load(quizId)
    }

    // The attempt list is what the taking flow changes, so returning to this screen has to re-read
    // it — otherwise a just-submitted attempt still shows as "Sedang dikerjakan". Same handshake
    // the letter/achievement lists use for their own "a child screen changed my data" case.
    val refreshNeeded by navController.currentBackStackEntry
        ?.savedStateHandle
        ?.getStateFlow(REFRESH_KEY, false)
        ?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }

    LaunchedEffect(refreshNeeded) {
        if (refreshNeeded) {
            viewModel.refresh()
            navController.currentBackStackEntry?.savedStateHandle?.set(REFRESH_KEY, false)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is QuizDetailEffect.NavigateToTaking ->
                    navController.navigate(LmsRoutes.quizAttempt(effect.quizId))

                is QuizDetailEffect.NavigateToAttemptResult ->
                    navController.navigate(LmsRoutes.quizAttemptResult(effect.attemptId))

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
        modifier = modifier,
    )
}

/** Set by the taking screen on its way out so this screen reloads its attempt list. */
internal const val REFRESH_KEY = "lms.quiz.refreshAttempts"

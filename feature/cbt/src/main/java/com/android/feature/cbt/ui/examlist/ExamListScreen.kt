package com.android.feature.cbt.ui.examlist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ToastManager
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun ExamListScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: ExamListViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is ExamListEffect.ShowToast -> ToastManager.showToast(effect.message)
                is ExamListEffect.NavigateToRoute -> navController.navigate(effect.route)
            }
        }
    }

    ExamListContent(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onRefresh = viewModel::refresh,
        onRetry = viewModel::refresh,
        onExamClick = viewModel::onExamClick,
        modifier = modifier,
    )
}

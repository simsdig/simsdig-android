package com.android.feature.violation.ui.points

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.violation.navigation.ViolationRoutes
import org.koin.androidx.compose.koinViewModel

@Composable
fun ViolationPointsScreen(
    navController: NavController,
    backStackEntry: NavBackStackEntry,
    modifier: Modifier = Modifier,
    viewModel: ViolationPointsViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val savedState = backStackEntry.savedStateHandle
    val refreshNeeded by savedState.getStateFlow(VIOLATION_POINTS_REFRESH_KEY, false).collectAsStateWithLifecycle()

    LaunchedEffect(refreshNeeded) {
        if (refreshNeeded) {
            savedState[VIOLATION_POINTS_REFRESH_KEY] = false
            viewModel.refresh()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is ViolationPointsEffect.NavigateBack -> navController.popBackStack()
                is ViolationPointsEffect.NavigateToStudent ->
                    navController.navigate(ViolationRoutes.student(effect.studentId)) { launchSingleTop = true }
                is ViolationPointsEffect.ShowToast -> ToastManager.showToast(effect.message, ToastType.ERROR)
            }
        }
    }

    ViolationPointsContent(
        uiState = uiState,
        actions = ViolationPointsActions(
            onNavigateBack = viewModel::navigateBack,
            onSearchChange = viewModel::onSearchChange,
            onClassSelected = viewModel::onClassSelected,
            onAtLimitToggled = viewModel::onAtLimitToggled,
            onRefresh = viewModel::refresh,
            onLoadMore = viewModel::loadMore,
            onRetry = viewModel::retry,
            onOpenStudent = viewModel::openStudent
        ),
        modifier = modifier
    )
}

package com.android.feature.violation.ui.student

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
import com.android.feature.violation.ui.list.VIOLATION_REFRESH_KEY
import com.android.feature.violation.ui.points.VIOLATION_POINTS_REFRESH_KEY
import org.koin.androidx.compose.koinViewModel

@Composable
fun ViolationStudentScreen(
    navController: NavController,
    backStackEntry: NavBackStackEntry,
    modifier: Modifier = Modifier,
    viewModel: ViolationStudentViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // The report detail flags its previous entry after a decision or a delete; here that entry is this screen.
    val savedState = backStackEntry.savedStateHandle
    val reportChanged by savedState.getStateFlow(VIOLATION_REFRESH_KEY, false).collectAsStateWithLifecycle()

    LaunchedEffect(reportChanged) {
        if (reportChanged) {
            savedState[VIOLATION_REFRESH_KEY] = false
            viewModel.onReportChanged()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is ViolationStudentEffect.NavigateBack -> navController.popBackStack()
                is ViolationStudentEffect.NavigateToReport ->
                    navController.navigate(ViolationRoutes.detail(effect.violationId)) { launchSingleTop = true }
                is ViolationStudentEffect.ShowToast -> ToastManager.showToast(effect.message, ToastType.ERROR)
                is ViolationStudentEffect.ShowSuccess -> ToastManager.showToast(effect.message, ToastType.SUCCESS)
                is ViolationStudentEffect.PointsAreStale ->
                    navController.previousBackStackEntry?.savedStateHandle?.set(VIOLATION_POINTS_REFRESH_KEY, true)
                is ViolationStudentEffect.ReportListIsStale ->
                    runCatching { navController.getBackStackEntry(ViolationRoutes.LIST) }.getOrNull()
                        ?.savedStateHandle?.set(VIOLATION_REFRESH_KEY, true)
            }
        }
    }

    ViolationStudentContent(
        uiState = uiState,
        actions = ViolationStudentActions(
            onNavigateBack = viewModel::navigateBack,
            onRetry = viewModel::load,
            onRefresh = viewModel::load,
            onOpenReport = viewModel::openReport,
            onOpenReduction = viewModel::openReduction,
            onPointsChange = viewModel::onPointsChange,
            onReasonChange = viewModel::onReasonChange,
            onAchievementSelected = viewModel::onAchievementSelected,
            onRetryAchievements = viewModel::loadAchievements,
            onDismissReduction = viewModel::dismissReduction,
            onSubmitReduction = viewModel::submitReduction
        ),
        modifier = modifier
    )
}

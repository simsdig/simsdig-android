package com.android.feature.violation.ui.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import com.android.core.common.Resource
import com.android.core.common.files.ResolveAssetUrlUseCase
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.violation.navigation.ViolationRoutes
import com.android.feature.violation.ui.components.ViolationPhotoUrls
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun ViolationListScreen(
    navController: NavController,
    backStackEntry: NavBackStackEntry,
    modifier: Modifier = Modifier,
    viewModel: ViolationListViewModel = koinViewModel(),
    resolveAssetUrl: ResolveAssetUrlUseCase = koinInject()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val photoUrls = remember(resolveAssetUrl) {
        ViolationPhotoUrls { key -> (resolveAssetUrl(key) as? Resource.Success)?.data }
    }

    val savedState = backStackEntry.savedStateHandle
    val refreshNeeded by savedState.getStateFlow(VIOLATION_REFRESH_KEY, false).collectAsStateWithLifecycle()

    LaunchedEffect(refreshNeeded) {
        if (refreshNeeded) {
            savedState.set(VIOLATION_REFRESH_KEY, false)
            viewModel.refresh()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is ViolationListEffect.NavigateBack -> navController.popBackStack()
                is ViolationListEffect.NavigateToCreate ->
                    navController.navigate(ViolationRoutes.CREATE) { launchSingleTop = true }
                is ViolationListEffect.NavigateToPoints ->
                    navController.navigate(ViolationRoutes.POINTS) { launchSingleTop = true }
                is ViolationListEffect.NavigateToDetail ->
                    navController.navigate(ViolationRoutes.detail(effect.violationId)) { launchSingleTop = true }
                is ViolationListEffect.ShowToast -> ToastManager.showToast(effect.message, ToastType.ERROR)
            }
        }
    }

    ViolationListContent(
        uiState = uiState,
        photoUrls = photoUrls,
        actions = ViolationListActions(
            onNavigateBack = viewModel::navigateBack,
            onSearchChange = viewModel::onSearchChange,
            onStatusSelected = viewModel::onStatusSelected,
            onDateFromChange = viewModel::onDateFromChange,
            onDateToChange = viewModel::onDateToChange,
            onClearDates = viewModel::onClearDates,
            onRefresh = viewModel::refresh,
            onLoadMore = viewModel::loadMore,
            onRetry = viewModel::retry,
            onOpenReport = viewModel::openReport,
            onCreate = viewModel::openCreate,
            onOpenPoints = viewModel::openPoints
        ),
        modifier = modifier
    )
}

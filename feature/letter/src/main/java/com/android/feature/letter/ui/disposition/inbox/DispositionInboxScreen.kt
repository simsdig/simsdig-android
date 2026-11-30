package com.android.feature.letter.ui.disposition.inbox

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.letter.navigation.LetterRoutes
import org.koin.androidx.compose.koinViewModel

@Composable
fun DispositionInboxScreen(
    navController: NavController,
    // This screen's own entry: currentBackStackEntry is the child's while one is on top.
    backStackEntry: NavBackStackEntry,
    viewModel: DispositionInboxViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val savedState = backStackEntry.savedStateHandle
    val changed by savedState.getStateFlow(LetterRoutes.DISPOSITION_CHANGED_KEY, false)
        .collectAsStateWithLifecycle()

    LaunchedEffect(changed) {
        if (changed) {
            viewModel.onDispositionChanged()
            savedState.set(LetterRoutes.DISPOSITION_CHANGED_KEY, false)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                DispositionInboxEffect.NavigateBack -> navController.popBackStack()
                is DispositionInboxEffect.NavigateToDetail ->
                    navController.navigate(LetterRoutes.dispositionDetail(effect.incomingLetterId))
                is DispositionInboxEffect.NavigateToOutgoing ->
                    navController.navigate(LetterRoutes.outgoingDetail(effect.outgoingLetterId))
                is DispositionInboxEffect.NavigateToRequest ->
                    navController.navigate(LetterRoutes.detail(effect.letterId))
                is DispositionInboxEffect.ShowToast ->
                    ToastManager.showToast(effect.message, if (effect.isError) ToastType.ERROR else ToastType.SUCCESS)
            }
        }
    }

    val actions = remember(viewModel) {
        DispositionInboxActions(
            onBack = viewModel::navigateBack,
            onTabSelected = viewModel::onTabSelected,
            onRefresh = viewModel::onRefresh,
            onRetry = viewModel::onRetry,
            onLoadMore = viewModel::onLoadMore,
            onOverdueChange = viewModel::onOverdueChange,
            onRowClick = viewModel::onRowClick,
        )
    }

    DispositionInboxContent(uiState = uiState, actions = actions)
}

package com.android.coreapp.ui.screen.notification

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun NotificationScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: NotificationViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is NotificationEffect.ShowToast ->
                    ToastManager.showToast(effect.message, ToastType.ERROR)
            }
        }
    }

    NotificationContent(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onRefresh = viewModel::refresh,
        onLoadMore = viewModel::loadMore,
        onItemClick = viewModel::open,
        onMarkAllRead = viewModel::markAllAsRead,
        onDelete = viewModel::delete,
        onClearAll = viewModel::clearAll,
        modifier = modifier,
    )
}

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

/**
 * The notification inbox as a destination (AND-137). It used to be a `DropdownMenu` hung off the
 * bell, which is what forced the two workarounds that are now gone: paging by an explicit button,
 * because a lazy list nested in a dropdown fights the dropdown's own scroll, and a confirmation
 * that rewrote the "Kosongkan" label in place, because a dialog opened from a dropdown dismisses
 * the dropdown underneath it.
 *
 * This is its own [NotificationViewModel] instance — the factory in `ViewModelModule` hands one to
 * every ViewModelStoreOwner that asks — so the copy Beranda keeps for the badge is untouched by
 * what happens here. Beranda re-reads its own on ON_RESUME, which is when it becomes visible again.
 *
 * Opening a row does not pop this screen: [NotificationViewModel.open] emits a `PushNavigationEvent`
 * and `PushRouteResolver` pushes the destination on top, so back from there returns to this list.
 */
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
                // Every effect the ViewModel emits is a write that failed and was rolled back, so
                // they all read as errors.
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

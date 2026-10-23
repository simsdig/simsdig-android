package com.android.feature.roombooking.ui.list

import com.android.core.designsystem.components.toast.ToastManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.roombooking.navigation.RoomBookingRoutes
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun RoomBookingListScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: RoomBookingListViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
        val shouldShowMyBookings = savedStateHandle
            ?.remove<Boolean>(RoomBookingRoutes.RESULT_SHOW_MY_BOOKINGS)
        if (shouldShowMyBookings == true) {
            viewModel.selectTab(RoomBookingTab.MY_BOOKINGS)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is RoomBookingListEffect.NavigateToCreate ->
                    navController.navigate(RoomBookingRoutes.create(effect.roomId))

                is RoomBookingListEffect.ShowToast ->
                    ToastManager.showToast(effect.message)
            }
        }
    }

    RoomBookingListContent(
        uiState = uiState,
        onTabSelected = viewModel::selectTab,
        onRoomQueryChange = viewModel::onRoomQueryChange,
        onStatusFilterChange = viewModel::onStatusFilterChange,
        onRoomClick = viewModel::openRoom,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onBack = { navController.popBackStack() },
        onBookingClick = viewModel::openBooking,
        onDismissSheet = viewModel::dismissSheet,
        onCancelBooking = viewModel::cancelSelectedBooking,
        modifier = modifier,
    )
}

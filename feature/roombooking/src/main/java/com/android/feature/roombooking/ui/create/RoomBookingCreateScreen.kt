package com.android.feature.roombooking.ui.create

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.roombooking.navigation.RoomBookingRoutes
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun RoomBookingCreateScreen(
    navController: NavController,
    roomId: String,
    modifier: Modifier = Modifier,
    viewModel: RoomBookingCreateViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(roomId) {
        viewModel.start(roomId)
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is RoomBookingCreateEffect.NavigateToBookings -> {
                    // Tell the list screen (the entry we're popping back to) to land on
                    // "Peminjaman Saya" instead of whichever tab was showing before.
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(RoomBookingRoutes.RESULT_SHOW_MY_BOOKINGS, true)
                    navController.popBackStack()
                }

                is RoomBookingCreateEffect.ShowToast ->
                    Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    RoomBookingCreateContent(
        uiState = uiState,
        onRoomChange = viewModel::onRoomChange,
        onStartDateChange = viewModel::onStartDateChange,
        onEndDateChange = viewModel::onEndDateChange,
        onStartTimeChange = viewModel::onStartTimeChange,
        onEndTimeChange = viewModel::onEndTimeChange,
        onPurposeChange = viewModel::onPurposeChange,
        onSubmit = viewModel::submit,
        onRetryLoad = viewModel::retryLoad,
        onBack = { navController.popBackStack() },
        modifier = modifier,
    )
}

package com.android.feature.calendar.ui.calendar

import com.android.core.designsystem.components.toast.ToastManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun CalendarScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: CalendarViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is CalendarEffect.ShowToast ->
                    ToastManager.showToast(effect.message)
            }
        }
    }

    CalendarContent(
        uiState = uiState,
        onPreviousMonth = viewModel::onPreviousMonth,
        onNextMonth = viewModel::onNextMonth,
        onRefresh = viewModel::refresh,
        onBack = { navController.popBackStack() },
        onDayClick = viewModel::onDaySelected,
        onEntryClick = viewModel::onEntryClick,
        onSheetDismiss = viewModel::onSheetDismiss,
        onRetry = viewModel::refresh,
        modifier = modifier,
    )
}

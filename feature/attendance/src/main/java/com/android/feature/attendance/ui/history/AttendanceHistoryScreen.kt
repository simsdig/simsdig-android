package com.android.feature.attendance.ui.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun AttendanceHistoryScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AttendanceHistoryViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is AttendanceHistoryEffect.NavigateBack -> {
                    navController.popBackStack()
                }
            }
        }
    }

    AttendanceHistoryContent(
        uiState = uiState,
        onMonthYearChanged = viewModel::onMonthYearChanged,
        onLoadMore = viewModel::loadMore,
        onRefresh = viewModel::refresh,
        onNavigateBack = { navController.popBackStack() },
        modifier = modifier
    )
}

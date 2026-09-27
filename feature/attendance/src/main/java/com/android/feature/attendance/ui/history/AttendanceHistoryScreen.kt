package com.android.feature.attendance.ui.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.theme.DarkAppColors
import com.android.core.designsystem.theme.LocalAppColors
import com.android.feature.attendance.navigation.AttendanceRoutes
import org.koin.androidx.compose.koinViewModel

/** Stateful: owns the ViewModel and the navigation. The layout is [AttendanceHistoryContent]. */
@Composable
fun AttendanceHistoryScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AttendanceHistoryViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AttendanceHistoryContent(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onSelectMonth = viewModel::selectMonth,
        onSelectFilter = viewModel::selectFilter,
        onOpenDay = { date ->
            navController.navigate(AttendanceRoutes.historyDetail(date)) { launchSingleTop = true }
        },
        onRefresh = viewModel::refresh,
        modifier = modifier
    )
}

/** Stateful: owns the ViewModel. The layout is [AttendanceHistoryDetailContent]. */
@Composable
fun AttendanceHistoryDetailScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AttendanceHistoryDetailViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AttendanceHistoryDetailContent(
        uiState = uiState,
        isDark = LocalAppColors.current == DarkAppColors,
        onBack = { navController.popBackStack() },
        onRetry = viewModel::retry,
        modifier = modifier
    )
}

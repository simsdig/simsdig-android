package com.android.feature.attendance.ui.history

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.theme.DarkAppColors
import com.android.core.designsystem.theme.LocalAppColors
import com.android.feature.attendance.navigation.AttendanceRoutes
import com.android.feature.attendance.ui.openEvidence
import com.android.feature.attendance.util.export.shareAttendanceExport
import org.koin.androidx.compose.koinViewModel

/** Stateful: owns the ViewModel, the navigation and the share sheet. The layout is [AttendanceHistoryContent]. */
@Composable
fun AttendanceHistoryScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AttendanceHistoryViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // A day withdrawn on its own page changes this month's list, and may be today on Presensi behind.
    val refreshNeeded by navController.currentBackStackEntry
        ?.savedStateHandle
        ?.getStateFlow(AttendanceRoutes.REFRESH_KEY, false)
        ?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
    LaunchedEffect(refreshNeeded) {
        if (refreshNeeded) {
            viewModel.refresh()
            navController.currentBackStackEntry?.savedStateHandle?.set(AttendanceRoutes.REFRESH_KEY, false)
            navController.previousBackStackEntry?.savedStateHandle?.set(AttendanceRoutes.REFRESH_KEY, true)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is AttendanceHistoryEffect.Share -> runCatching { shareAttendanceExport(context, effect.file, effect.format) }
                    .onFailure { Log.w("AttendanceHistory", "No app took the download", it) }
            }
        }
    }

    AttendanceHistoryContent(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onSelectMonth = viewModel::selectMonth,
        onSelectFilter = viewModel::selectFilter,
        onOpenDay = { date ->
            navController.navigate(AttendanceRoutes.historyDetail(date)) { launchSingleTop = true }
        },
        onRefresh = viewModel::refresh,
        onExport = viewModel::export,
        onCancelExport = viewModel::cancelExport,
        onDismissExportError = viewModel::dismissExportError,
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
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                // The list behind re-reads the month, and the Presensi screen behind it today.
                AttendanceHistoryDetailEffect.Cancelled -> {
                    navController.previousBackStackEntry?.savedStateHandle?.set(AttendanceRoutes.REFRESH_KEY, true)
                    navController.popBackStack()
                }
            }
        }
    }

    AttendanceHistoryDetailContent(
        uiState = uiState,
        isDark = LocalAppColors.current == DarkAppColors,
        onBack = { navController.popBackStack() },
        onRetry = viewModel::retry,
        onOpenEvidence = { url -> openEvidence(context, url) },
        onRequestCancel = viewModel::requestCancel,
        onConfirmCancel = viewModel::confirmCancel,
        onDismissCancel = viewModel::dismissCancel,
        onDismissCancelError = viewModel::dismissCancelError,
        modifier = modifier
    )
}

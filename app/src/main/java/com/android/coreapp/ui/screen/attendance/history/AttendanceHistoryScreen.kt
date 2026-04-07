package com.android.coreapp.ui.screen.attendance.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun AttendanceHistoryScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AttendanceHistoryViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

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
        onEvent = viewModel::onEvent,
        onNavigateBack = { navController.popBackStack() },
        modifier = modifier
    )
}

package com.android.feature.profile.ui.loginhistory

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import org.koin.androidx.compose.koinViewModel

@Composable
fun LoginHistoryScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: LoginHistoryViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LoginHistoryContent(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onRefresh = viewModel::onRefresh,
        onRetry = viewModel::onRetry,
        onLoadMore = viewModel::onLoadMore,
        onRetryLoadMore = viewModel::onRetryLoadMore,
        modifier = modifier,
    )
}

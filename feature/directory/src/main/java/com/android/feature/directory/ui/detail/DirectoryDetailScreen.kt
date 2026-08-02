package com.android.feature.directory.ui.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ToastManager
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.navigation.DirectoryRoutes
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun DirectoryDetailScreen(
    navController: NavController,
    kind: DirectoryKind,
    profileId: String,
    userId: String,
    modifier: Modifier = Modifier,
    viewModel: DirectoryDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(kind, profileId, userId) {
        viewModel.load(kind = kind, profileId = profileId, userId = userId)
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is DirectoryDetailEffect.ShowToast ->
                    ToastManager.showToast(message = effect.message, type = effect.type)
            }
        }
    }

    DirectoryDetailContent(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onEdit = {
            navController.navigate(
                DirectoryRoutes.edit(kind = kind, profileId = profileId, userId = userId),
            )
        },
        modifier = modifier,
    )
}

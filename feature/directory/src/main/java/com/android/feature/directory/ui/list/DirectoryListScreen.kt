package com.android.feature.directory.ui.list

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
fun DirectoryListScreen(
    navController: NavController,
    kind: DirectoryKind,
    modifier: Modifier = Modifier,
    viewModel: DirectoryListViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(kind) { viewModel.start(kind) }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is DirectoryListEffect.NavigateToDetail -> navController.navigate(
                    DirectoryRoutes.detail(
                        kind = kind,
                        profileId = effect.profileId,
                        userId = effect.userId,
                    ),
                )

                is DirectoryListEffect.ShowToast ->
                    ToastManager.showToast(message = effect.message, type = effect.type)
            }
        }
    }

    DirectoryListContent(
        uiState = uiState,
        onQueryChange = viewModel::onQueryChange,
        onGenderChange = viewModel::onGenderChange,
        onEmploymentStatusChange = viewModel::onEmploymentStatusChange,
        onPersonClick = viewModel::openPerson,
        onLoadMore = viewModel::loadMore,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onBack = { navController.popBackStack() },
        modifier = modifier,
    )
}

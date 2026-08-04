package com.android.feature.extracurricular.ui.list

import com.android.core.designsystem.components.toast.ToastManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.extracurricular.navigation.ExtracurricularRoutes
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun ExtracurricularListScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: ExtracurricularListViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is ExtracurricularListEffect.NavigateToDetail ->
                    navController.navigate(ExtracurricularRoutes.detail(effect.slug, effect.id))

                is ExtracurricularListEffect.ShowToast ->
                    ToastManager.showToast(effect.message)
            }
        }
    }

    ExtracurricularListContent(
        uiState = uiState,
        onQueryChange = viewModel::onQueryChange,
        onRefresh = viewModel::refresh,
        onBack = { navController.popBackStack() },
        onOpenDetail = viewModel::openDetail,
        onRetry = viewModel::refresh,
        modifier = modifier,
    )
}

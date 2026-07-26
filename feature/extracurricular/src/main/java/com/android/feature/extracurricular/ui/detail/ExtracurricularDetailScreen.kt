package com.android.feature.extracurricular.ui.detail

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
fun ExtracurricularDetailScreen(
    navController: NavController,
    slug: String,
    modifier: Modifier = Modifier,
    viewModel: ExtracurricularDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(slug) {
        viewModel.load(slug)
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is ExtracurricularDetailEffect.ShowToast ->
                    ToastManager.showToast(effect.message)
            }
        }
    }

    ExtracurricularDetailContent(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onApplyClick = viewModel::onApplyClick,
        onConfirmApply = viewModel::confirmApply,
        onDismissConfirm = viewModel::dismissConfirm,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

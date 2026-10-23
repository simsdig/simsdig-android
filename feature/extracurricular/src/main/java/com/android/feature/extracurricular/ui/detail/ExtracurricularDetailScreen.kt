package com.android.feature.extracurricular.ui.detail

import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.extracurricular.navigation.ExtracurricularRoutes
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun ExtracurricularDetailScreen(
    navController: NavController,
    slug: String,
    modifier: Modifier = Modifier,
    id: String? = null,
    viewModel: ExtracurricularDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(slug, id) {
        viewModel.load(slug, id)
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is ExtracurricularDetailEffect.ShowToast -> ToastManager.showToast(
                    message = effect.message,
                    type = if (effect.isError) ToastType.ERROR else ToastType.SUCCESS,
                )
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
        onManageClick = {
            val clubId = uiState.detail?.id ?: id
            if (!clubId.isNullOrBlank()) {
                navController.navigate(ExtracurricularRoutes.manage(clubId))
            }
        },
        modifier = modifier,
    )
}

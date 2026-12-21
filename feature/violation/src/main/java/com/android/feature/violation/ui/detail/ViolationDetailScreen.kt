package com.android.feature.violation.ui.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.common.Resource
import com.android.core.common.files.ResolveAssetUrlUseCase
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.core.designsystem.components.zoom.ImageViewerHost
import com.android.feature.violation.ui.components.ViolationPhotoUrls
import com.android.feature.violation.ui.list.VIOLATION_REFRESH_KEY
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun ViolationDetailScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: ViolationDetailViewModel = koinViewModel(),
    resolveAssetUrl: ResolveAssetUrlUseCase = koinInject()
) {
    val uiState = viewModel.uiState.collectAsStateWithLifecycle().value
    val photoUrls = remember(resolveAssetUrl) {
        ViolationPhotoUrls { key -> (resolveAssetUrl(key) as? Resource.Success)?.data }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is ViolationDetailEffect.NavigateBack -> navController.popBackStack()
                is ViolationDetailEffect.ShowToast -> ToastManager.showToast(effect.message, ToastType.ERROR)
                is ViolationDetailEffect.ShowSuccess -> ToastManager.showToast(effect.message, ToastType.SUCCESS)
                is ViolationDetailEffect.ListIsStale ->
                    navController.previousBackStackEntry?.savedStateHandle?.set(VIOLATION_REFRESH_KEY, true)
                is ViolationDetailEffect.Deleted -> {
                    ToastManager.showToast(effect.message, ToastType.SUCCESS)
                    navController.previousBackStackEntry?.savedStateHandle?.set(VIOLATION_REFRESH_KEY, true)
                    navController.popBackStack()
                }
            }
        }
    }

    ImageViewerHost(modifier = modifier) {
        ViolationDetailContent(
            uiState = uiState,
            photoUrls = photoUrls,
            actions = ViolationDetailActions(
                onNavigateBack = viewModel::navigateBack,
                onRetry = viewModel::load,
                onRequestDelete = viewModel::requestDelete,
                onDismissDelete = viewModel::dismissDelete,
                onConfirmDelete = viewModel::confirmDelete,
                onRequestApprove = viewModel::requestApprove,
                onDismissApprove = viewModel::dismissApprove,
                onConfirmApprove = viewModel::confirmApprove,
                onRequestReject = viewModel::requestReject,
                onRejectNoteChange = viewModel::onRejectNoteChange,
                onDismissReject = viewModel::dismissReject,
                onConfirmReject = viewModel::confirmReject
            )
        )
    }
}

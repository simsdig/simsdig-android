package com.android.feature.achievement.ui.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.preview.FilePreviewDialog
import com.android.core.designsystem.components.preview.rememberDownloadFile
import com.android.core.designsystem.components.toast.ErrorToast
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.achievement.navigation.AchievementRoutes
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel

@Composable
fun AchievementDetailScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AchievementDetailViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var toastMessage by remember { mutableStateOf<String?>(null) }

    // Only the Prestasi list listens for this key with this meaning; a detail opened from a
    // notification has some other screen behind it.
    fun markListStale() {
        navController.previousBackStackEntry
            ?.takeIf { it.destination.route == AchievementRoutes.LIST }
            ?.savedStateHandle
            ?.set("refresh", true)
    }

    LaunchedEffect(key1 = Unit) {
        val achievementId = navController.currentBackStackEntry
            ?.arguments
            ?.getString(AchievementRoutes.ARG_ACHIEVEMENT_ID)
        if (achievementId != null) {
            viewModel.loadDetail(achievementId)
        }
    }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is AchievementDetailEffect.NavigateBack -> navController.popBackStack()
                is AchievementDetailEffect.ShowToast -> toastMessage = effect.message
                is AchievementDetailEffect.ListChanged -> markListStale()
                is AchievementDetailEffect.ShowMessage ->
                    ToastManager.showToast(effect.message, effect.type)
                is AchievementDetailEffect.Deleted -> {
                    ToastManager.showToast(effect.message, ToastType.SUCCESS)
                    markListStale()
                    navController.popBackStack()
                }
                is AchievementDetailEffect.NavigateToEdit ->
                    navController.navigate(AchievementRoutes.edit(effect.achievementId))
            }
        }
    }

    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    val savedEdit by savedStateHandle
        ?.getStateFlow("refresh", false)
        ?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }

    LaunchedEffect(savedEdit) {
        if (savedEdit) {
            savedStateHandle?.set("refresh", false)
            markListStale()
            viewModel.refresh()
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3000)
            toastMessage = null
        }
    }

    var previewedCertificate by remember { mutableStateOf<String?>(null) }
    val download = rememberDownloadFile()

    Box(modifier = modifier.fillMaxSize()) {
        AchievementDetailContent(
            uiState = uiState,
            onRefresh = viewModel::refresh,
            onNavigateBack = viewModel::navigateBack,
            onEdit = viewModel::editAchievement,
            onOpenAttachment = { previewedCertificate = it },
            moderation = AchievementModerationActions(
                onApprove = viewModel::approve,
                onOpenReject = viewModel::openRejectDialog,
                onRejectNoteChange = viewModel::updateRejectNote,
                onDismissReject = viewModel::dismissRejectDialog,
                onSubmitReject = viewModel::submitReject,
                onRequestDelete = viewModel::requestDelete,
                onDismissDelete = viewModel::dismissDelete,
                onConfirmDelete = viewModel::confirmDelete
            )
        )

        ErrorToast(
            visible = toastMessage != null,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
    }

    previewedCertificate?.let { reference ->
        FilePreviewDialog(
            reference = reference,
            title = uiState.achievement?.name ?: "Sertifikat",
            heading = "Sertifikat Prestasi",
            onDismiss = { previewedCertificate = null },
            onDownload = { resolvedUrl ->
                download(resolvedUrl, reference.substringBefore('?').substringAfterLast('/'))
                previewedCertificate = null
            }
        )
    }
}

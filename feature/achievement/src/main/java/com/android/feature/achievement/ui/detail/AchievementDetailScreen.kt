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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.preview.FilePreviewDialog
import com.android.core.designsystem.components.preview.downloadFile
import com.android.core.designsystem.components.toast.ErrorToast
import com.android.feature.achievement.navigation.AchievementRoutes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun AchievementDetailScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AchievementDetailViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var toastMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(key1 = Unit) {
        val achievementId = navController.currentBackStackEntry
            ?.arguments
            ?.getString(AchievementRoutes.ARG_ACHIEVEMENT_ID)
        if (achievementId != null) {
            viewModel.loadDetail(achievementId)
        }
    }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is AchievementDetailEffect.NavigateBack -> navController.popBackStack()
                is AchievementDetailEffect.ShowToast -> toastMessage = effect.message
                is AchievementDetailEffect.NavigateToEdit ->
                    navController.navigate(AchievementRoutes.edit(effect.achievementId))
            }
        }
    }

    // The form signals a successful save on this entry's handle before popping, so the record the
    // reader returns to is the one they just changed rather than the cached one they left.
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    val savedEdit by savedStateHandle
        ?.getStateFlow("refresh", false)
        ?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }

    LaunchedEffect(savedEdit) {
        if (savedEdit) {
            savedStateHandle?.set("refresh", false)
            viewModel.refresh()
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3000)
            toastMessage = null
        }
    }

    // The certificate opens in a dialog over this screen rather than in a browser: it is one field
    // of the record being read, so leaving the app to see it loses the record.
    var previewedCertificate by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    Box(modifier = modifier.fillMaxSize()) {
        AchievementDetailContent(
            uiState = uiState,
            onRefresh = viewModel::refresh,
            onNavigateBack = viewModel::navigateBack,
            onEdit = viewModel::editAchievement,
            onOpenAttachment = { previewedCertificate = it }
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
            // Downloading is the way out for a file the dialog cannot render (and for keeping a
            // copy). The name comes off the reference, since the achievement name is not a filename.
            onDownload = { resolvedUrl ->
                downloadFile(
                    context = context,
                    url = resolvedUrl,
                    fileName = reference.substringBefore('?').substringAfterLast('/')
                )
                previewedCertificate = null
            }
        )
    }
}

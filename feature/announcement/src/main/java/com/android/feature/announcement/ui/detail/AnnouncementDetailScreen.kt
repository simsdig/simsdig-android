package com.android.feature.announcement.ui.detail

import com.android.core.designsystem.components.toast.ToastManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.android.core.designsystem.components.preview.FilePreviewDialog
import com.android.core.designsystem.components.preview.rememberDownloadFile
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun AnnouncementDetailScreen(
    navController: NavController,
    ref: AnnouncementRef,
    modifier: Modifier = Modifier,
    viewModel: AnnouncementDetailViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(ref) {
        viewModel.load(ref)
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is AnnouncementDetailEffect.NavigateBack -> navController.popBackStack()
                is AnnouncementDetailEffect.ShowToast ->
                    ToastManager.showToast(effect.message)
            }
        }
    }

    // The address survives a rotation; the attachment is looked up again in the detail the ViewModel kept.
    var previewedUrl by rememberSaveable { mutableStateOf<String?>(null) }
    val previewed = previewedUrl?.let { url ->
        uiState.announcement?.let { detail -> (detail.photos + detail.documents).firstOrNull { it.url == url } }
    }
    // Outside the dialog, which closes on download: below Android 10 the save picker outlives it.
    val download = rememberDownloadFile()

    AnnouncementDetailContent(
        uiState = uiState,
        onBack = viewModel::navigateBack,
        onOpenAttachment = { previewedUrl = it.url },
        modifier = modifier
    )

    previewed?.let { attachment ->
        FilePreviewDialog(
            reference = attachment.url,
            title = attachment.fileName,
            heading = "Lampiran Pengumuman",
            onDismiss = { previewedUrl = null },
            onDownload = { resolvedUrl ->
                download(resolvedUrl, attachment.fileName)
                previewedUrl = null
            }
        )
    }
}

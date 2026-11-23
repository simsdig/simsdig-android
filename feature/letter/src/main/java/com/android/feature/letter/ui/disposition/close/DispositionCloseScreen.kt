package com.android.feature.letter.ui.disposition.close

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.common.files.PickedFile
import com.android.core.common.files.readPickedFile
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.letter.navigation.LetterRoutes
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel

// Larger than the upload ceiling on purpose: a photo is read whole, then shrunk to 2 MiB.
private const val MAX_READ_BYTES = 25L * 1024 * 1024

private val PROOF_MIME_TYPES = arrayOf("application/pdf", "image/jpeg", "image/png")

@Composable
fun DispositionCloseScreen(
    navController: NavController,
    viewModel: DispositionCloseViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val assigneePicker by viewModel.assigneePicker.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val remainingSlots by rememberUpdatedState(uiState.remainingProofSlots)

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                DispositionCloseEffect.NavigateBack -> navController.popBackStack()
                DispositionCloseEffect.Done -> {
                    navController.previousBackStackEntry?.savedStateHandle?.set(LetterRoutes.DISPOSITION_CHANGED_KEY, true)
                    navController.popBackStack()
                }
                is DispositionCloseEffect.ShowToast ->
                    ToastManager.showToast(effect.message, if (effect.isError) ToastType.ERROR else ToastType.SUCCESS)
            }
        }
    }

    val scanLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val pages = GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pages.orEmpty()
        pages.forEachIndexed { index, page ->
            scope.launch(Dispatchers.IO) {
                val picked = context.contentResolver.readPickedFile(page.imageUri, MAX_READ_BYTES)
                withContext(Dispatchers.Main) { viewModel.onFilePicked(picked.asScannedPage(index)) }
            }
        }
    }

    val pickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            scope.launch(Dispatchers.IO) {
                val picked = context.contentResolver.readPickedFile(uri, MAX_READ_BYTES)
                withContext(Dispatchers.Main) { viewModel.onFilePicked(picked) }
            }
        }
    }

    val actions = remember(viewModel) {
        DispositionCloseActions(
            onBack = viewModel::navigateBack,
            onRetry = viewModel::load,
            onResultChange = viewModel::onResultChange,
            onPointsChange = viewModel::onPointsChange,
            onNoteChange = viewModel::onNoteChange,
            onDecisionChange = viewModel::onDecisionChange,
            onOpenAssignees = viewModel.assigneePicker::open,
            onAssigneeQuery = viewModel.assigneePicker::onQueryChange,
            onAssigneeRetry = viewModel.assigneePicker::retry,
            onAssigneeDismiss = viewModel.assigneePicker::dismiss,
            onAssigneeToggle = viewModel::onAssigneeToggle,
            onAssigneeRemove = viewModel::onAssigneeRemove,
            onScan = {
                val activity = context.findActivity()
                if (activity == null || remainingSlots <= 0) return@DispositionCloseActions
                val options = GmsDocumentScannerOptions.Builder()
                    .setGalleryImportAllowed(true)
                    .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                    .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                    .setPageLimit(remainingSlots)
                    .build()
                GmsDocumentScanning.getClient(options)
                    .getStartScanIntent(activity)
                    .addOnSuccessListener { sender -> scanLauncher.launch(IntentSenderRequest.Builder(sender).build()) }
                    .addOnFailureListener {
                        scope.launch { ToastManager.showToast("Pemindai dokumen tidak bisa dibuka", ToastType.ERROR) }
                    }
            },
            onPickFile = { pickLauncher.launch(PROOF_MIME_TYPES) },
            onProofRemove = viewModel::onProofRemove,
            onSubmit = viewModel::submit,
        )
    }

    DispositionCloseContent(uiState = uiState, assigneePicker = assigneePicker, actions = actions)
}

// The scanner hands over a content URI that may have no display name or type; every page needs both.
private fun PickedFile.asScannedPage(index: Int): PickedFile {
    if (this !is PickedFile.Read || (!name.isNullOrBlank() && !mimeType.isNullOrBlank())) return this
    val pageName = name?.takeIf { it.isNotBlank() } ?: "scan-${System.currentTimeMillis()}-${index + 1}.jpg"
    return PickedFile.Read(pageName, mimeType?.takeIf { it.isNotBlank() } ?: "image/jpeg", bytes)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

package com.android.feature.letter.ui.disposition.close

import androidx.activity.compose.rememberLauncherForActivityResult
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
import com.android.core.common.files.readPickedFile
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.letter.navigation.LetterRoutes
import com.android.feature.letter.ui.upload.MAX_READ_BYTES
import com.android.feature.letter.ui.upload.rememberDocumentScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel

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

    val scan = rememberDocumentScanner(
        onPages = { pages -> pages.forEach(viewModel::onFilePicked) },
        onError = { message -> scope.launch { ToastManager.showToast(message, ToastType.ERROR) } },
    )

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
            onScan = { if (remainingSlots > 0) scan(remainingSlots) },
            onPickFile = { pickLauncher.launch(PROOF_MIME_TYPES) },
            onProofRemove = viewModel::onProofRemove,
            onSubmit = viewModel::submit,
        )
    }

    DispositionCloseContent(uiState = uiState, assigneePicker = assigneePicker, actions = actions)
}

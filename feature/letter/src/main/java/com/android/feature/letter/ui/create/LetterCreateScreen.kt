package com.android.feature.letter.ui.create

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ErrorToast
import com.android.core.designsystem.components.toast.SuccessToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun LetterCreateScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: LetterCreateViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var isToastError by remember { mutableStateOf(false) }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is LetterCreateEffect.ShowToast -> {
                    toastMessage = effect.message
                    isToastError = effect.isError
                }
                is LetterCreateEffect.NavigateBack -> {
                    navController.previousBackStackEntry?.savedStateHandle?.set("refresh", true)
                    navController.popBackStack()
                }
            }
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3000)
            toastMessage = null
        }
    }

    val attachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            scope.launch(Dispatchers.IO) {
                val contentResolver = context.contentResolver

                var fileName = "unknown_file"
                var fileSize: Long = 0
                val mimeType = contentResolver.getType(it) ?: "application/octet-stream"

                contentResolver.query(it, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIndex != -1) {
                            fileName = cursor.getString(nameIndex)
                        }
                        if (sizeIndex != -1) {
                            fileSize = cursor.getLong(sizeIndex)
                        }
                    }
                }

                val allowedMimeTypes =
                    listOf("application/pdf", "image/jpeg", "image/png", "image/jpg")
                if (mimeType !in allowedMimeTypes) {
                    viewModel.showValidationError("Format file tidak didukung.")
                    return@launch
                }

                val maxSizeBytes = 5 * 1024 * 1024
                if (fileSize > maxSizeBytes) {
                    viewModel.showValidationError("Ukuran file terlalu besar. Maksimal 5MB.")
                    return@launch
                }

                contentResolver.openInputStream(it)?.use { inputStream ->
                    val bytes = inputStream.readBytes()
                    viewModel.pickAttachment(bytes, fileName, mimeType)
                }
            }
        }
    }

    val actions = remember(viewModel) {
        LetterCreateActions(
            onUpdateLetterType = viewModel::updateLetterType,
            onUpdateTitle = viewModel::updateTitle,
            onUpdateDescription = viewModel::updateDescription,
            onUpdateCcList = viewModel::updateCcList,
            onUpdateIsPrinted = viewModel::updateIsPrinted,
            onSelectStartDate = viewModel::selectStartDate,
            onSelectEndDate = viewModel::selectEndDate,
            onSelectStartTime = viewModel::selectStartTime,
            onSelectEndTime = viewModel::selectEndTime,
            onRemoveAttachment = viewModel::removeAttachment,
            onSubmit = viewModel::submit,
            onNavigateBack = viewModel::navigateBack,
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        LetterCreateContent(
            uiState = uiState,
            actions = actions,
            onPickAttachment = { attachmentLauncher.launch("*/*") }
        )

        SuccessToast(
            visible = toastMessage != null && !isToastError,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )

        ErrorToast(
            visible = toastMessage != null && isToastError,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
    }
}

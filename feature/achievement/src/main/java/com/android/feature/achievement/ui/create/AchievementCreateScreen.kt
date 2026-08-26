package com.android.feature.achievement.ui.create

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

/**
 * The achievement form, in either of its two modes: [achievementId] null files a new achievement,
 * anything else amends that one. One screen serves both so the rules CR-727 tightened are written
 * once — see [AchievementFormMode].
 */
@Composable
fun AchievementCreateScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    achievementId: String? = null,
    viewModel: AchievementCreateViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(achievementId) { viewModel.start(achievementId) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var isToastError by remember { mutableStateOf(false) }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is AchievementCreateEffect.ShowToast -> {
                    toastMessage = effect.message
                    isToastError = effect.isError
                }
                is AchievementCreateEffect.NavigateBack -> {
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

    val photoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            scope.launch(Dispatchers.IO) {
                val resolver = context.contentResolver
                var fileName = "foto"
                var fileSize = 0L
                val mimeType = resolver.getType(it) ?: "application/octet-stream"
                resolver.query(it, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIndex != -1) fileName = cursor.getString(nameIndex)
                        if (sizeIndex != -1) fileSize = cursor.getLong(sizeIndex)
                    }
                }
                val allowed = listOf("image/jpeg", "image/png", "image/jpg")
                if (mimeType !in allowed) {
                    viewModel.showValidationError("Format foto tidak didukung (PNG/JPG).")
                    return@launch
                }
                if (fileSize > 5 * 1024 * 1024) {
                    viewModel.showValidationError("Ukuran foto terlalu besar. Maksimal 5MB.")
                    return@launch
                }
                resolver.openInputStream(it)?.use { input ->
                    viewModel.pickPhoto(input.readBytes(), fileName, mimeType)
                }
            }
        }
    }

    val attachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            scope.launch(Dispatchers.IO) {
                val resolver = context.contentResolver
                var fileName = "lampiran"
                var fileSize = 0L
                val mimeType = resolver.getType(it) ?: "application/octet-stream"
                resolver.query(it, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIndex != -1) fileName = cursor.getString(nameIndex)
                        if (sizeIndex != -1) fileSize = cursor.getLong(sizeIndex)
                    }
                }
                val allowed = listOf("application/pdf", "image/jpeg", "image/png", "image/jpg")
                if (mimeType !in allowed) {
                    viewModel.showValidationError("Format file tidak didukung (PDF/PNG/JPG).")
                    return@launch
                }
                if (fileSize > 5 * 1024 * 1024) {
                    viewModel.showValidationError("Ukuran file terlalu besar. Maksimal 5MB.")
                    return@launch
                }
                resolver.openInputStream(it)?.use { input ->
                    viewModel.pickAttachment(input.readBytes(), fileName, mimeType)
                }
            }
        }
    }

    val actions = remember(viewModel) {
        AchievementCreateActions(
            onUpdateParticipantType = viewModel::updateParticipantType,
            onUpdateMembers = viewModel::updateMembers,
            onUpdateType = viewModel::updateType,
            onUpdateLevel = viewModel::updateLevel,
            onUpdateName = viewModel::updateName,
            onUpdateOrganizer = viewModel::updateOrganizer,
            onUpdateRank = viewModel::updateRank,
            onUpdateNoRank = viewModel::updateNoRank,
            onSelectDate = viewModel::selectDate,
            onRemovePhoto = viewModel::removePhoto,
            onRemoveAttachment = viewModel::removeAttachment,
            onSubmit = viewModel::submit,
            onNavigateBack = viewModel::navigateBack,
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        AchievementCreateContent(
            uiState = uiState,
            actions = actions,
            onPickPhoto = { photoLauncher.launch("image/*") },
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

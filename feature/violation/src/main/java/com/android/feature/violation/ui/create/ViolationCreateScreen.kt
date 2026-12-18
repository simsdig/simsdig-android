package com.android.feature.violation.ui.create

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.android.core.common.files.readPickedFile
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.violation.domain.model.ViolationRules
import com.android.feature.violation.ui.create.components.PhotoSourceSheet
import com.android.feature.violation.ui.list.VIOLATION_REFRESH_KEY
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import org.koin.androidx.compose.koinViewModel

@Composable
fun ViolationCreateScreen(navController: NavHostController) {
    val viewModel: ViolationCreateViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is ViolationCreateEffect.ShowToast -> ToastManager.showToast(
                    message = effect.message,
                    type = if (effect.isError) ToastType.ERROR else ToastType.SUCCESS
                )
                ViolationCreateEffect.Submitted -> {
                    navController.previousBackStackEntry?.savedStateHandle?.set(VIOLATION_REFRESH_KEY, true)
                    navController.popBackStack()
                }
            }
        }
    }

    var showPhotoSource by remember { mutableStateOf(false) }
    var cameraFile by remember { mutableStateOf<File?>(null) }

    fun deliver(uri: Uri, cleanup: File? = null) {
        scope.launch {
            val picked = withContext(Dispatchers.IO) {
                context.contentResolver.readPickedFile(uri, ViolationRules.MAX_PHOTO_BYTES)
                    .also { cleanup?.delete() }
            }
            viewModel.onPickPhoto(picked)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) deliver(uri)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val file = cameraFile
        cameraFile = null
        if (taken && file != null) {
            deliver(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file), cleanup = file)
        } else {
            file?.delete()
        }
    }
    fun launchCamera() {
        val file = File.createTempFile("violation_evidence_", ".jpg", context.cacheDir)
        cameraFile = file
        cameraLauncher.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
    }
    // The app declares CAMERA for Presensi, and once declared the system camera intent is refused without the grant.
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            launchCamera()
        } else {
            scope.launch {
                ToastManager.showToast(
                    message = "Izin kamera diperlukan untuk mengambil foto bukti",
                    type = ToastType.ERROR
                )
            }
        }
    }

    val actions = remember(viewModel, navController) {
        ViolationCreateActions(
            onStudentQueryChange = viewModel::onStudentQueryChange,
            onToggleStudent = viewModel::onToggleStudent,
            onSelectType = viewModel::onSelectType,
            onReloadTypes = viewModel::onReloadTypes,
            onSelectDate = viewModel::onSelectDate,
            onDatePickerOpened = viewModel::refreshToday,
            onDescriptionChange = viewModel::onDescriptionChange,
            onPickPhoto = { showPhotoSource = true },
            onRetryPhoto = viewModel::onRetryPhoto,
            onRemovePhoto = viewModel::onRemovePhoto,
            onSubmit = viewModel::onSubmit,
            onNavigateBack = { if (!viewModel.uiState.value.isSubmitting) navController.popBackStack() }
        )
    }

    BackHandler(enabled = uiState.isSubmitting) { }

    ViolationCreateContent(uiState = uiState, actions = actions)

    if (showPhotoSource) {
        PhotoSourceSheet(
            onCamera = {
                showPhotoSource = false
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                if (granted) launchCamera() else cameraPermission.launch(Manifest.permission.CAMERA)
            },
            onGallery = {
                showPhotoSource = false
                galleryLauncher.launch("image/*")
            },
            onDismiss = { showPhotoSource = false }
        )
    }
}

package com.android.feature.violation.ui.create

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.android.core.common.files.readPickedFile
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.violation.domain.model.ViolationRules
import com.android.feature.violation.ui.list.VIOLATION_REFRESH_KEY
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

    val photoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val picked = withContext(Dispatchers.IO) {
                    context.contentResolver.readPickedFile(uri, ViolationRules.MAX_PHOTO_BYTES)
                }
                viewModel.onPickPhoto(picked)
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
            onPickPhoto = { photoLauncher.launch("image/*") },
            onRetryPhoto = viewModel::onRetryPhoto,
            onRemovePhoto = viewModel::onRemovePhoto,
            onSubmit = viewModel::onSubmit,
            onNavigateBack = { if (!viewModel.uiState.value.isSubmitting) navController.popBackStack() }
        )
    }

    BackHandler(enabled = uiState.isSubmitting) { }

    ViolationCreateContent(uiState = uiState, actions = actions)
}

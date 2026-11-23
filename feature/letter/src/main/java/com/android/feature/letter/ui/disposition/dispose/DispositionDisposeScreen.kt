package com.android.feature.letter.ui.disposition.dispose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.letter.navigation.LetterRoutes
import org.koin.androidx.compose.koinViewModel

@Composable
fun DispositionDisposeScreen(
    navController: NavController,
    viewModel: DispositionDisposeViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val picker by viewModel.picker.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                DispositionDisposeEffect.NavigateBack -> navController.popBackStack()
                DispositionDisposeEffect.Done -> {
                    navController.previousBackStackEntry?.savedStateHandle?.set(LetterRoutes.DISPOSITION_CHANGED_KEY, true)
                    navController.popBackStack()
                }
                is DispositionDisposeEffect.ShowToast ->
                    ToastManager.showToast(effect.message, if (effect.isError) ToastType.ERROR else ToastType.SUCCESS)
            }
        }
    }

    val actions = remember(viewModel) {
        DispositionDisposeActions(
            onBack = viewModel::navigateBack,
            onRetry = viewModel::load,
            onNatureChange = viewModel::onNatureChange,
            onOpenPicker = viewModel.picker::open,
            onPickerQuery = viewModel.picker::onQueryChange,
            onPickerRetry = viewModel.picker::retry,
            onPickerDismiss = viewModel.picker::dismiss,
            onRecipientSelected = viewModel::onRecipientSelected,
            onInstructionChange = viewModel::onInstructionChange,
            onNoteChange = viewModel::onNoteChange,
            onDeadlineChange = viewModel::onDeadlineChange,
            onSubmit = viewModel::submit,
        )
    }

    DispositionDisposeContent(uiState = uiState, picker = picker, actions = actions)
}

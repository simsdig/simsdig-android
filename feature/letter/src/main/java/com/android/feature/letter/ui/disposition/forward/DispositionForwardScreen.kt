package com.android.feature.letter.ui.disposition.forward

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
fun DispositionForwardScreen(
    navController: NavController,
    viewModel: DispositionForwardViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val picker by viewModel.picker.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                DispositionForwardEffect.NavigateBack -> navController.popBackStack()
                DispositionForwardEffect.Done -> {
                    navController.previousBackStackEntry?.savedStateHandle?.set(LetterRoutes.DISPOSITION_CHANGED_KEY, true)
                    navController.popBackStack()
                }
                is DispositionForwardEffect.ShowToast ->
                    ToastManager.showToast(effect.message, if (effect.isError) ToastType.ERROR else ToastType.SUCCESS)
            }
        }
    }

    val actions = remember(viewModel) {
        DispositionForwardActions(
            onBack = viewModel::navigateBack,
            onRetry = viewModel::load,
            onOpenPicker = viewModel.picker::open,
            onPickerQuery = viewModel.picker::onQueryChange,
            onPickerRetry = viewModel.picker::retry,
            onPickerDismiss = viewModel.picker::dismiss,
            onRecipientSelected = viewModel::onRecipientSelected,
            onInstructionChange = viewModel::onInstructionChange,
            onNoteChange = viewModel::onNoteChange,
            onSubmit = viewModel::submit,
        )
    }

    DispositionForwardContent(uiState = uiState, picker = picker, actions = actions)
}

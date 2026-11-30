package com.android.feature.letter.ui.outgoing.detail

import androidx.activity.compose.BackHandler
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
fun OutgoingLetterDetailScreen(
    navController: NavController,
    viewModel: OutgoingLetterDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Tell the inbox below to reload only when an answer actually went through.
    BackHandler(enabled = uiState.changed) { viewModel.navigateBack() }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                OutgoingLetterDetailEffect.NavigateBack -> {
                    if (viewModel.uiState.value.changed) {
                        navController.previousBackStackEntry?.savedStateHandle
                            ?.set(LetterRoutes.DISPOSITION_CHANGED_KEY, true)
                    }
                    navController.popBackStack()
                }
                is OutgoingLetterDetailEffect.ShowToast ->
                    ToastManager.showToast(effect.message, if (effect.isError) ToastType.ERROR else ToastType.SUCCESS)
            }
        }
    }

    val actions = remember(viewModel) {
        OutgoingLetterDetailActions(
            onBack = viewModel::navigateBack,
            onRefresh = viewModel::onRefresh,
            onRetry = viewModel::onRetry,
            onActionClick = viewModel::onActionClick,
            onDismissSheet = viewModel::onDismissSheet,
            onSubmit = viewModel::submit,
            onVersionClick = viewModel::onVersionClick,
            onDismissVersion = viewModel::onDismissVersion,
        )
    }

    OutgoingLetterDetailContent(uiState = uiState, actions = actions)
}

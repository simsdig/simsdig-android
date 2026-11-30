package com.android.feature.letter.ui.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ErrorToast
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.letter.navigation.LetterRoutes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun LetterDetailScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: LetterDetailViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var toastMessage by remember { mutableStateOf<String?>(null) }

    // The revise form pops with "refresh" once it resubmitted: read the request again and tell the lists below.
    val reviseDone by navController.currentBackStackEntry
        ?.savedStateHandle
        ?.getStateFlow("refresh", false)
        ?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }

    LaunchedEffect(reviseDone) {
        if (reviseDone) {
            navController.currentBackStackEntry?.savedStateHandle?.set("refresh", false)
            viewModel.onChangedBelow()
        }
    }

    // Tell the inbox below to reload only when a decision actually went through.
    BackHandler(enabled = uiState.changed) { viewModel.navigateBack() }

    LaunchedEffect(key1 = Unit) {
        val letterId = navController.currentBackStackEntry?.arguments?.getString("letterId")
        if (letterId != null) {
            viewModel.loadDetail(letterId)
        }
    }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is LetterDetailEffect.NavigateBack -> {
                    if (viewModel.uiState.value.changed) {
                        navController.previousBackStackEntry?.savedStateHandle
                            ?.set(LetterRoutes.DISPOSITION_CHANGED_KEY, true)
                    }
                    navController.previousBackStackEntry?.savedStateHandle?.set("refresh", true)
                    navController.popBackStack()
                }
                is LetterDetailEffect.ShowToast -> {
                    toastMessage = effect.message
                }
                is LetterDetailEffect.ShowSuccess ->
                    ToastManager.showToast(effect.message, ToastType.SUCCESS)
                is LetterDetailEffect.NavigateToRevise -> {
                    navController.navigate(LetterRoutes.revise(effect.id))
                }
                is LetterDetailEffect.LetterDeleted -> {
                    navController.previousBackStackEntry?.savedStateHandle?.apply {
                        set("refresh", true)
                        set("successMessage", "Surat berhasil dihapus")
                    }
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

    Box(modifier = modifier.fillMaxSize()) {
        LetterDetailContent(
            uiState = uiState,
            onRefresh = viewModel::refresh,
            onNavigateBack = viewModel::navigateBack,
            onNavigateToRevise = viewModel::navigateToRevise,
            onRequestDelete = viewModel::requestDelete,
            onDismissDelete = viewModel::dismissDeleteDialog,
            onConfirmDelete = viewModel::confirmDelete,
            onDecisionClick = viewModel::onDecisionClick,
            onDismissDecision = viewModel::onDismissDecision,
            onSubmitDecision = viewModel::decide
        )

        ErrorToast(
            visible = toastMessage != null,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
    }
}

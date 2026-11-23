package com.android.feature.letter.ui.disposition.detail

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.letter.navigation.LetterRoutes
import org.koin.androidx.compose.koinViewModel

@Composable
fun DispositionDetailScreen(
    navController: NavController,
    // This screen's own entry: currentBackStackEntry is the child's while one is on top.
    backStackEntry: NavBackStackEntry,
    viewModel: DispositionDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    val savedState = backStackEntry.savedStateHandle
    val childChanged by savedState.getStateFlow(LetterRoutes.DISPOSITION_CHANGED_KEY, false)
        .collectAsStateWithLifecycle()

    LaunchedEffect(childChanged) {
        if (childChanged) {
            viewModel.onChildChanged()
            savedState.set(LetterRoutes.DISPOSITION_CHANGED_KEY, false)
        }
    }

    // Tell the inbox below to reload only when something here actually changed.
    BackHandler(enabled = uiState.changed) { viewModel.navigateBack() }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            val id = viewModel.incomingLetterId.takeIf { it.isNotBlank() }
            // A second tap lands after this entry left RESUMED for the child, so it is ignored.
            fun open(route: String) {
                if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
                navController.navigate(route) { launchSingleTop = true }
            }
            when (effect) {
                DispositionDetailEffect.NavigateBack -> {
                    if (viewModel.uiState.value.changed) {
                        navController.previousBackStackEntry?.savedStateHandle?.set(LetterRoutes.DISPOSITION_CHANGED_KEY, true)
                    }
                    navController.popBackStack()
                }
                DispositionDetailEffect.NavigateToDispose -> id?.let { open(LetterRoutes.dispositionDispose(it)) }
                DispositionDetailEffect.NavigateToForward -> id?.let { open(LetterRoutes.dispositionForward(it)) }
                DispositionDetailEffect.NavigateToClose -> id?.let { open(LetterRoutes.dispositionClose(it)) }
                is DispositionDetailEffect.ShowToast ->
                    ToastManager.showToast(effect.message, if (effect.isError) ToastType.ERROR else ToastType.SUCCESS)
            }
        }
    }

    val actions = remember(viewModel) {
        DispositionDetailActions(
            onBack = viewModel::navigateBack,
            onRefresh = viewModel::onRefresh,
            onRetry = viewModel::onRetry,
            onDispose = viewModel::onDispose,
            onForward = viewModel::onForward,
            onClose = viewModel::onClose,
            onCommentChange = viewModel::onCommentChange,
            onSendComment = viewModel::sendComment,
        )
    }

    DispositionDetailContent(uiState = uiState, actions = actions)
}

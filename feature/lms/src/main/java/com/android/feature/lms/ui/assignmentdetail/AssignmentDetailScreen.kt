package com.android.feature.lms.ui.assignmentdetail

import com.android.core.designsystem.components.toast.ToastManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.lms.navigation.LmsRoutes
import com.android.feature.lms.ui.components.SuccessAnimationOverlay
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun AssignmentDetailScreen(
    navController: NavController,
    assignmentId: String,
    modifier: Modifier = Modifier,
    viewModel: AssignmentDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var celebrating by remember { mutableStateOf(false) }

    LaunchedEffect(assignmentId) {
        viewModel.load(assignmentId)
    }

    // Set when the state appears, so the Kembali button and system back both carry it.
    LaunchedEffect(uiState.isUnavailable) {
        if (uiState.isUnavailable) {
            navController.previousBackStackEntry?.savedStateHandle?.set(LmsRoutes.RESULT_CLASSWORK_CHANGED, true)
        }
    }

    // Flush the autosave debounce so text typed just before leaving is not dropped.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.flushAnswer() }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is AssignmentDetailEffect.ShowToast ->
                    ToastManager.showToast(effect.message)

                AssignmentDetailEffect.Celebrate -> celebrating = true

                AssignmentDetailEffect.NavigateBack -> navController.popBackStack()
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AssignmentDetailContent(
            uiState = uiState,
            onBack = viewModel::back,
            onRefresh = viewModel::refresh,
            onPickFile = viewModel::pickFile,
            onAnswerChange = viewModel::onAnswerChange,
            onAddLink = viewModel::addLink,
            onRemoveAttachment = viewModel::removeAttachment,
            onSubmit = viewModel::submit,
            onUnsubmit = viewModel::unsubmit,
        )
        SuccessAnimationOverlay(
            visible = celebrating,
            onFinished = { celebrating = false },
            message = "Tugas terkirim!",
        )
    }
}

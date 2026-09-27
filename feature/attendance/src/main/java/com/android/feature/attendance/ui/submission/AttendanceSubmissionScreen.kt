package com.android.feature.attendance.ui.submission

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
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
import com.android.core.designsystem.components.toast.InfoToast
import com.android.core.designsystem.components.toast.SuccessToast
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.attendance.navigation.AttendanceRoutes
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel

/** Stateful: owns the ViewModel and turns its effects into toasts. The layout is [AttendanceSubmissionContent]. */
@Composable
fun AttendanceSubmissionScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AttendanceSubmissionViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastType by remember { mutableStateOf(ToastType.INFO) }

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is AttendanceSubmissionEffect.ShowToast -> {
                    toastMessage = effect.message
                    toastType = effect.type
                }
                // Flagged now rather than on back: the reader may file several before leaving.
                AttendanceSubmissionEffect.StatusChanged ->
                    navController.previousBackStackEntry?.savedStateHandle?.set(AttendanceRoutes.REFRESH_KEY, true)
            }
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3500)
            toastMessage = null
        }
    }

    Box(modifier = modifier) {
        AttendanceSubmissionContent(
            uiState = uiState,
            onNavigateBack = { navController.popBackStack() },
            onRetry = viewModel::retry,
            onSelectStatus = viewModel::selectStatus,
            onFromDateChanged = viewModel::onFromDateChanged,
            onToDateChanged = viewModel::onToDateChanged,
            onNoteChanged = viewModel::onNoteChanged,
            onEvidenceSelected = viewModel::onEvidenceSelected,
            onRemoveEvidence = viewModel::removeEvidence,
            onSubmit = viewModel::submit,
            onRequestCancel = viewModel::requestCancel,
            onConfirmCancel = viewModel::confirmCancel,
            onDismissCancel = viewModel::dismissCancel
        )

        SuccessToast(
            visible = toastMessage != null && toastType == ToastType.SUCCESS,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
        ErrorToast(
            visible = toastMessage != null && toastType == ToastType.ERROR,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
        InfoToast(
            visible = toastMessage != null && (toastType == ToastType.INFO || toastType == ToastType.WARNING),
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        )
    }
}

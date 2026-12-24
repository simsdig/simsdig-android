package com.android.feature.classroster.ui.detail

import com.android.core.designsystem.components.toast.ToastManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun ClassRosterDetailScreen(
    navController: NavController,
    classId: String,
    modifier: Modifier = Modifier,
    viewModel: ClassRosterDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(classId) {
        viewModel.load(classId)
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is ClassRosterDetailEffect.ShowToast -> ToastManager.showToast(effect.message)
            }
        }
    }

    ClassRosterDetailContent(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onToggleStudent = viewModel::toggleStudentSelection,
        onOpenAssignSheet = viewModel::openAssignSheet,
        onDismissAssignSheet = viewModel::dismissAssignSheet,
        onAvailableStudentsQueryChange = viewModel::onAvailableStudentsQueryChange,
        onRetryAvailableStudents = viewModel::retryAvailableStudents,
        onToggleAvailableStudent = viewModel::toggleAvailableStudentSelection,
        onConfirmAssign = viewModel::confirmAssign,
        onOpenMoveSheet = viewModel::openMoveSheet,
        onDismissMoveSheet = viewModel::dismissMoveSheet,
        onMoveTargetQueryChange = viewModel::onMoveTargetQueryChange,
        onSelectMoveTarget = viewModel::selectMoveTarget,
        onConfirmMove = viewModel::confirmMove,
        onOpenUnassignDialog = viewModel::openUnassignDialog,
        onDismissUnassignDialog = viewModel::dismissUnassignDialog,
        onUnassignStatusChange = viewModel::setUnassignStatus,
        onConfirmUnassign = viewModel::confirmUnassign,
        modifier = modifier,
    )
}

package com.android.feature.extracurricular.ui.manage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun ExtracurricularManageScreen(
    navController: NavController,
    id: String,
    modifier: Modifier = Modifier,
    viewModel: ExtracurricularManageViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(id) {
        viewModel.load(id)
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is ExtracurricularManageEffect.ShowToast -> ToastManager.showToast(
                    message = effect.message,
                    type = if (effect.isError) ToastType.ERROR else ToastType.SUCCESS,
                )
            }
        }
    }

    val pickImage = rememberImagePicker(
        onPicked = { target, image ->
            viewModel.onImagePicked(
                target = target,
                fileName = image.fileName,
                mimeType = image.mimeType,
                bytes = image.bytes,
                previewUri = image.previewUri,
            )
        },
        onFailed = { message -> ToastManager.showToastGlobal(message, ToastType.ERROR) },
    )

    ExtracurricularManageContent(
        uiState = uiState,
        callbacks = ManageCallbacks(
            onBack = { navController.popBackStack() },
            onRetry = viewModel::retry,
            onTabChange = viewModel::onTabChange,
            onDismissDialog = viewModel::dismissDialog,
            onApprove = viewModel::onApprove,
            onRejectClick = viewModel::onRejectClick,
            onRejectNoteChange = viewModel::onRejectNoteChange,
            onConfirmReject = viewModel::confirmReject,
            onEditRoleClick = viewModel::onEditRoleClick,
            onAddMemberClick = viewModel::onAddMemberClick,
            onMemberDraftChange = viewModel::onMemberDraftChange,
            onConfirmMemberDraft = viewModel::confirmMemberDraft,
            onRemoveMemberClick = viewModel::onRemoveMemberClick,
            onConfirmRemoveMember = viewModel::confirmRemoveMember,
            onAddScheduleClick = viewModel::onAddScheduleClick,
            onEditScheduleClick = viewModel::onEditScheduleClick,
            onScheduleDraftChange = viewModel::onScheduleDraftChange,
            onConfirmScheduleDraft = viewModel::confirmScheduleDraft,
            onDeleteSchedule = viewModel::onDeleteSchedule,
            onAddProgramClick = viewModel::onAddProgramClick,
            onEditProgramClick = viewModel::onEditProgramClick,
            onProgramDraftChange = viewModel::onProgramDraftChange,
            onConfirmProgramDraft = viewModel::confirmProgramDraft,
            onDeleteProgram = viewModel::onDeleteProgram,
            onDraftChange = viewModel::onDraftChange,
            onAddFaqClick = viewModel::onAddFaqClick,
            onEditFaqClick = viewModel::onEditFaqClick,
            onFaqDraftChange = viewModel::onFaqDraftChange,
            onConfirmFaqDraft = viewModel::confirmFaqDraft,
            onDeleteFaq = viewModel::onDeleteFaq,
            onPickImage = pickImage,
            onBannerRemoved = viewModel::onBannerRemoved,
            onProgramImageRemoved = viewModel::onProgramImageRemoved,
            onSave = viewModel::save,
            onDiscard = viewModel::discardChanges,
        ),
        modifier = modifier,
    )
}

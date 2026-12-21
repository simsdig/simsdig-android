package com.android.feature.violation.ui.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.violation.domain.model.ViolationStatus
import com.android.feature.violation.ui.components.ViolationPhotoUrls
import com.android.feature.violation.ui.detail.RejectDialogState
import com.android.feature.violation.ui.detail.ViolationDetailActions
import com.android.feature.violation.ui.detail.ViolationDetailContent
import com.android.feature.violation.ui.detail.ViolationDetailUiState

@Preview(name = "Light", widthDp = 412, heightDp = 915, showBackground = true)
@Preview(
    name = "Dark",
    widthDp = 412,
    heightDp = 915,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
private annotation class DetailPreviews

@DetailPreviews
@Composable
private fun DetailPendingOwnPreview() {
    CoreAppTheme {
        ViolationDetailContent(
            uiState = ViolationDetailUiState(
                isLoading = false,
                report = previewReport("1", ViolationStatus.PENDING),
                currentUserId = "u1"
            ),
            photoUrls = ViolationPhotoUrls.None,
            actions = ViolationDetailActions()
        )
    }
}

@DetailPreviews
@Composable
private fun DetailManagerReviewPreview() {
    CoreAppTheme {
        ViolationDetailContent(
            uiState = ViolationDetailUiState(
                isLoading = false,
                report = previewReport("1", ViolationStatus.PENDING),
                currentUserId = "manager",
                isManager = true
            ),
            photoUrls = ViolationPhotoUrls.None,
            actions = ViolationDetailActions()
        )
    }
}

@DetailPreviews
@Composable
private fun DetailRejectDialogPreview() {
    CoreAppTheme {
        ViolationDetailContent(
            uiState = ViolationDetailUiState(
                isLoading = false,
                report = previewReport("1", ViolationStatus.PENDING),
                currentUserId = "manager",
                isManager = true,
                rejectDialog = RejectDialogState(isVisible = true, error = "Alasan penolakan wajib diisi")
            ),
            photoUrls = ViolationPhotoUrls.None,
            actions = ViolationDetailActions()
        )
    }
}

@DetailPreviews
@Composable
private fun DetailApprovedPreview() {
    CoreAppTheme {
        ViolationDetailContent(
            uiState = ViolationDetailUiState(
                isLoading = false,
                report = previewReport("2", ViolationStatus.APPROVED),
                currentUserId = "u1"
            ),
            photoUrls = ViolationPhotoUrls.None,
            actions = ViolationDetailActions()
        )
    }
}

@DetailPreviews
@Composable
private fun DetailRejectedPreview() {
    CoreAppTheme {
        ViolationDetailContent(
            uiState = ViolationDetailUiState(
                isLoading = false,
                report = previewReport("3", ViolationStatus.REJECTED, reviewNote = "Bukti kurang jelas, mohon lampirkan foto lain."),
                currentUserId = "u1"
            ),
            photoUrls = ViolationPhotoUrls.None,
            actions = ViolationDetailActions()
        )
    }
}

@DetailPreviews
@Composable
private fun DetailUnavailablePreview() {
    CoreAppTheme {
        ViolationDetailContent(
            uiState = ViolationDetailUiState(
                isLoading = false,
                unavailableMessage = "Laporan ini hanya bisa dibuka oleh pelapornya."
            ),
            photoUrls = ViolationPhotoUrls.None,
            actions = ViolationDetailActions()
        )
    }
}

@DetailPreviews
@Composable
private fun DetailDeleteDialogPreview() {
    CoreAppTheme {
        ViolationDetailContent(
            uiState = ViolationDetailUiState(
                isLoading = false,
                report = previewReport("1", ViolationStatus.PENDING),
                currentUserId = "u1",
                showDeleteDialog = true
            ),
            photoUrls = ViolationPhotoUrls.None,
            actions = ViolationDetailActions()
        )
    }
}

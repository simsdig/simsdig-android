package com.android.feature.attendance.ui

import android.net.Uri
import com.android.feature.attendance.domain.model.AttendanceReason

/**
 * Lambda holder that funnels the stateless [AttendanceContent]'s callbacks into the
 * [AttendanceViewModel]'s public functions. The action-heavy attendance screen would otherwise
 * need a dozen individual lambda parameters — this bundles them, built once in the stateful
 * [AttendanceScreen] which owns the camera + location-permission launchers.
 */
data class AttendanceActions(
    val onMemoChanged: (String) -> Unit = {},
    val onPhotoCaptured: (Uri?) -> Unit = {},
    val onPhotoReadyForUpload: (ByteArray, String) -> Unit = { _, _ -> },
    val onRemovePhoto: () -> Unit = {},
    val onCameraUnavailable: () -> Unit = {},
    val onRetryLocation: () -> Unit = {},
    val onClockIn: () -> Unit = {},
    val onClockOut: () -> Unit = {},
    val onReasonSelected: (AttendanceReason) -> Unit = {},
    val onReasonPickerNoteChanged: (String) -> Unit = {},
    val onReasonPickerConfirmed: () -> Unit = {},
    val onReasonPickerDismissed: () -> Unit = {},
    val onRefresh: () -> Unit = {}
) {
    companion object {
        /** Wires an [AttendanceViewModel]'s public functions into an actions holder. */
        fun from(viewModel: AttendanceViewModel): AttendanceActions = AttendanceActions(
            onMemoChanged = viewModel::onMemoChanged,
            onPhotoCaptured = viewModel::onPhotoCaptured,
            onPhotoReadyForUpload = viewModel::onPhotoReadyForUpload,
            onRemovePhoto = viewModel::onRemovePhoto,
            onCameraUnavailable = viewModel::onCameraUnavailable,
            onRetryLocation = viewModel::retryLocation,
            onClockIn = viewModel::clockIn,
            onClockOut = viewModel::clockOut,
            onReasonSelected = viewModel::onReasonSelected,
            onReasonPickerNoteChanged = viewModel::onReasonPickerNoteChanged,
            onReasonPickerConfirmed = viewModel::onReasonPickerConfirmed,
            onReasonPickerDismissed = viewModel::onReasonPickerDismissed,
            onRefresh = viewModel::refresh
        )
    }
}

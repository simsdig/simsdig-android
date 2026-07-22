package com.android.feature.attendance.ui.scan

import com.android.feature.attendance.ui.components.ToastType

data class AttendanceScanUiState(
    val isProcessing: Boolean = false,
    val torchOn: Boolean = false
)

sealed interface AttendanceScanEffect {
    data object NavigateBack : AttendanceScanEffect
    data class ShowToast(val message: String, val type: ToastType) : AttendanceScanEffect
}

package com.android.feature.attendance.ui.components.permission

import androidx.compose.runtime.Composable
import com.android.feature.attendance.ui.components.AttendanceDialog
import com.android.feature.attendance.ui.components.DialogAction

@Composable
fun PermissionRationaleDialog(
    title: String,
    message: String,
    confirmText: String = "Izinkan",
    dismissText: String = "Nanti",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AttendanceDialog(
        title = title,
        body = message,
        actions = listOf(DialogAction(dismissText, onClick = onDismiss), DialogAction(confirmText, onClick = onConfirm)),
        onDismiss = onDismiss
    )
}

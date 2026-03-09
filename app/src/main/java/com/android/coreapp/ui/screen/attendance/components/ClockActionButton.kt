package com.android.coreapp.ui.screen.attendance.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.android.coreapp.ui.components.ButtonCustom
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Success

@Composable
fun ClockActionButton(
    hasClockedIn: Boolean,
    hasClockedOut: Boolean,
    isSubmitting: Boolean,
    isLocationReady: Boolean,
    onClockIn: () -> Unit,
    onClockOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isClockInMode = !hasClockedIn
    val isDisabled = hasClockedOut || isSubmitting || !isLocationReady

    ButtonCustom(
        text = when {
            isSubmitting -> "Memproses..."
            hasClockedOut -> "Sudah Absen Hari Ini"
            isClockInMode -> "Clock In"
            else -> "Clock Out"
        },
        onClick = { if (isClockInMode) onClockIn() else onClockOut() },
        enabled = !isDisabled,
        isFullWidth = true,
        backgroundColor = if (isClockInMode) Success else Error,
        textColor = Color.White,
        modifier = modifier
    )
}

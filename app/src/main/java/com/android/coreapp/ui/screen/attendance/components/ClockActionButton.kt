package com.android.coreapp.ui.screen.attendance.components

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.CircularProgressIndicator
import com.android.coreapp.ui.components.ButtonCustom
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Success

@Composable
fun ClockActionButton(
    hasClockedIn: Boolean,
    hasClockedOut: Boolean,
    isSubmitting: Boolean,
    isLocationReady: Boolean,
    isClockInEnabled: Boolean = true,
    isClockOutEnabled: Boolean = true,
    isWithinClockInWindow: Boolean = true,
    isWithinClockOutWindow: Boolean = false,
    hasEnteredClockOutPeriod: Boolean = false,
    onClockIn: () -> Unit,
    onClockOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isClockOutMode = hasClockedIn || (!hasClockedOut && hasEnteredClockOutPeriod)
    
    // Determine button state based on window and other factors
    val isDisabled = when {
        isSubmitting -> true
        isClockOutMode -> !isClockOutEnabled
        else -> !isClockInEnabled || hasClockedOut
    }
    
    // Generate button text
    val buttonText = when {
        isSubmitting -> "Memproses..."
        hasClockedOut -> "Sudah Absen Hari Ini"
        isClockOutMode && !isWithinClockOutWindow -> "Di Luar Jam Keluar"
        isClockOutMode -> "Presensi Keluar"
        !isWithinClockInWindow -> "Di Luar Jam Masuk"
        else -> "Presensi Masuk"
    }

    ButtonCustom(
        text = buttonText,
        onClick = {
            if (!isDisabled) {
                if (!isClockOutMode && isClockInEnabled) onClockIn() else if (isClockOutMode && isClockOutEnabled) onClockOut()
            }
        },
        enabled = !isDisabled,
        isFullWidth = true,
        backgroundColor = if (!isClockOutMode) Success else Error,
        textColor = Color.White,
        icon = if (isSubmitting) {
            {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
            }
        } else {
            null
        },
        animatedText = true,
        modifier = modifier
    )
}

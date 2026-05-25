package com.android.coreapp.ui.screen.attendance.components

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.CircularProgressIndicator
import com.android.coreapp.ui.components.ButtonCustom
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.Warning

@Composable
fun ClockActionButton(
    hasClockedIn: Boolean,
    hasClockedOut: Boolean,
    isSubmitting: Boolean,
    isLocationReady: Boolean,
    isMockLocationDetected: Boolean = false,
    isClockInEnabled: Boolean = true,
    isClockOutEnabled: Boolean = true,
    isWithinClockInWindow: Boolean = true,
    isWithinClockOutWindow: Boolean = false,
    hasEnteredClockOutPeriod: Boolean = false,
    isOutsideZone: Boolean = false,
    onClockIn: () -> Unit,
    onClockOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isClockOutMode = hasClockedIn || (!hasClockedOut && hasEnteredClockOutPeriod)
    val isOutsideZoneActive = !isClockOutMode && isOutsideZone && !hasClockedIn && !hasClockedOut

    val isDisabled = when {
        isSubmitting -> true
        isMockLocationDetected -> true
        !isLocationReady -> true
        isClockOutMode -> !isClockOutEnabled
        isOutsideZoneActive -> false  // luar zona: selalu bisa diklik
        else -> !isClockInEnabled || hasClockedOut
    }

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
                when {
                    isOutsideZoneActive -> onClockIn()
                    !isClockOutMode && isClockInEnabled -> onClockIn()
                    isClockOutMode && isClockOutEnabled -> onClockOut()
                }
            }
        },
        enabled = !isDisabled,
        isFullWidth = true,
        backgroundColor = when {
            isOutsideZoneActive -> Warning
            isClockOutMode -> Error
            else -> Success
        },
        textColor = Color.White,
        icon = if (isSubmitting) {
            {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color.White,
                    strokeWidth = 2.5.dp
                )
            }
        } else {
            null
        },
        animatedText = true,
        modifier = modifier.height(56.dp)
    )
}

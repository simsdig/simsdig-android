package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Secondary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.coreapp.ui.components.shimmerEffect
import com.android.feature.attendance.domain.model.Attendance
import com.android.feature.attendance.domain.model.AttendanceStatus
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Beranda widget "Presensi" (square, matches iOS TodayAttendanceCard): two time columns
 * (Masuk/Pulang) on top, a full-width CTA pill below. State reads from
 * [Attendance.checkInAt]/[checkOutAt]; red marks a late check-in or early check-out.
 */
@Composable
fun TodayAttendanceCard(
    attendance: Attendance?,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val checkedIn = attendance?.checkInAt != null
    val checkedOut = attendance?.checkOutAt != null
    val isLate = attendance?.status == AttendanceStatus.LATE
    val isEarlyLeave = (attendance?.earlyLeaveMinutes ?: 0) > 0
    val showLoading = isLoading && attendance == null

    SquareCard(modifier = modifier, onClick = onClick) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.weight(1f)) {
                if (showLoading) {
                    TimeColumnShimmer(modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.width(10.dp))
                    TimeColumnShimmer(modifier = Modifier.weight(1f))
                } else {
                    TimeColumn(
                        modifier = Modifier.weight(1f),
                        label = "Masuk",
                        time = attendance?.checkInAt.toClockTime(),
                        state = when {
                            !checkedIn -> TimeState.NONE
                            isLate -> TimeState.LATE
                            else -> TimeState.ON_TIME
                        }
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    TimeColumn(
                        modifier = Modifier.weight(1f),
                        label = "Pulang",
                        time = attendance?.checkOutAt.toClockTime(),
                        state = when {
                            !checkedOut -> TimeState.NONE
                            isEarlyLeave -> TimeState.LATE
                            else -> TimeState.ON_TIME
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            AttendanceCta(
                checkedIn = checkedIn,
                checkedOut = checkedOut,
                onClick = onClick
            )
        }
    }
}

private enum class TimeState { NONE, ON_TIME, LATE }

@Composable
private fun TimeColumn(
    label: String,
    time: String,
    state: TimeState,
    modifier: Modifier = Modifier
) {
    val timeColor = when (state) {
        TimeState.NONE -> TextDisabledLight
        TimeState.ON_TIME -> Success
        TimeState.LATE -> Error
    }
    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            fontFamily = CustomFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = time,
            fontFamily = CustomFontFamily,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.3).sp,
            color = timeColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "WIB",
            fontFamily = CustomFontFamily,
            fontSize = 10.sp,
            color = TextDisabledLight
        )
    }
}

@Composable
private fun TimeColumnShimmer(modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(10.dp)
                .clip(RoundedCornerShape(4.dp))
                .shimmerEffect()
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .width(50.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(4.dp))
                .shimmerEffect()
        )
    }
}

@Composable
private fun AttendanceCta(
    checkedIn: Boolean,
    checkedOut: Boolean,
    onClick: () -> Unit
) {
    val isDone = checkedIn && checkedOut
    val label = when {
        !checkedIn -> "Masuk"
        !checkedOut -> "Pulang"
        else -> "Selesai"
    }

    if (isDone) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Secondary.copy(alpha = 0.15f))
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondaryLight
            )
        }
    } else {
        Button(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Primary),
            contentPadding = PaddingValues(vertical = 10.dp),
            elevation = null
        ) {
            Text(
                text = label,
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
    }
}

// ISO UTC ("yyyy-MM-dd'T'HH:mm:ss[.SSS]'Z'") -> local "HH:mm", or "--:--".
private fun String?.toClockTime(): String {
    if (this.isNullOrEmpty()) return "--:--"
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'"
    )
    for (pattern in patterns) {
        try {
            val input = SimpleDateFormat(pattern, Locale.getDefault())
            input.timeZone = TimeZone.getTimeZone("UTC")
            val output = SimpleDateFormat("HH:mm", Locale.getDefault())
            output.timeZone = TimeZone.getDefault()
            val parsed = input.parse(this) ?: continue
            return output.format(parsed)
        } catch (_: Exception) {
            // try next pattern
        }
    }
    return "--:--"
}

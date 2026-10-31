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
import androidx.compose.runtime.remember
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
import com.android.feature.attendance.domain.model.AttendanceSlot
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** [timeZone] is the school's: window times are wall-clock, so both clocks must agree on which "07:00" is meant. */
@Composable
fun TodayAttendanceCard(
    attendance: AttendanceSlot?,
    timeZone: String?,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val checkedIn = attendance?.checkInAt != null
    val checkedOut = attendance?.checkOutAt != null
    val showLoading = isLoading && attendance == null
    val zoneId = remember(timeZone) {
        runCatching { ZoneId.of(timeZone.orEmpty()) }.getOrElse { ZoneId.systemDefault() }
    }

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
                        time = attendance?.checkInAt.toClockTime(zoneId),
                        state = checkInTimeState(attendance, zoneId)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    TimeColumn(
                        modifier = Modifier.weight(1f),
                        label = "Pulang",
                        time = attendance?.checkOutAt.toClockTime(zoneId),
                        state = checkOutTimeState(attendance, zoneId)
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

internal enum class TimeState { NONE, ON_TIME, LATE, UNKNOWN }

internal fun checkInTimeState(slot: AttendanceSlot?, zoneId: ZoneId): TimeState {
    val at = slot?.checkInAt?.secondOfDayIn(zoneId) ?: return TimeState.NONE
    val startAt = slot.window.startAt?.clockSecondOfDay() ?: return TimeState.UNKNOWN
    return if (at > startAt + slot.window.lateToleranceMinutes * 60) TimeState.LATE else TimeState.ON_TIME
}

internal fun checkOutTimeState(slot: AttendanceSlot?, zoneId: ZoneId): TimeState {
    val at = slot?.checkOutAt?.secondOfDayIn(zoneId) ?: return TimeState.NONE
    val endAt = slot.window.endAt?.clockSecondOfDay() ?: return TimeState.UNKNOWN
    return if (at < endAt - slot.window.earlyLeaveToleranceMinutes * 60) TimeState.LATE else TimeState.ON_TIME
}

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
        TimeState.UNKNOWN -> TextPrimaryLight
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
    val isDone = checkedOut
    val label = attendanceCtaLabel(checkedIn, checkedOut)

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

/** A Pulang without a Masuk, which some schools allow, still ends the day. */
internal fun attendanceCtaLabel(checkedIn: Boolean, checkedOut: Boolean): String = when {
    checkedOut -> "Selesai"
    checkedIn -> "Pulang"
    else -> "Masuk"
}

private val HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm")

private fun String?.toClockTime(zoneId: ZoneId): String =
    this?.zonedAt(zoneId)?.format(HOUR_MINUTE) ?: "--:--"

private fun String.secondOfDayIn(zoneId: ZoneId): Int? =
    zonedAt(zoneId)?.toLocalTime()?.toSecondOfDay()

private fun String.zonedAt(zoneId: ZoneId) = runCatching {
    OffsetDateTime.parse(this).atZoneSameInstant(zoneId)
}.recoverCatching {
    Instant.parse(this).atZone(zoneId)
}.getOrNull()

private fun String.clockSecondOfDay(): Int? {
    val parts = split(':')
    if (parts.size < 2) return null
    val hour = parts[0].trim().toIntOrNull() ?: return null
    val minute = parts[1].trim().toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour * 3600 + minute * 60
}

internal fun schoolZone(timeZone: String?): ZoneId =
    runCatching { ZoneId.of(timeZone.orEmpty()) }.getOrElse { ZoneId.systemDefault() }

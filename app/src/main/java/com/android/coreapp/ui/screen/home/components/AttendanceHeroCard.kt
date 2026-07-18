package com.android.coreapp.ui.screen.home.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Secondary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.feature.attendance.domain.model.Attendance
import com.android.feature.attendance.domain.model.AttendanceStatus
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * The beranda hero: today's attendance is the thesis of the screen.
 *
 * State-driven — the whole card (times, status pill, the day-arc, and the primary
 * action) reshapes around whether the user has checked in / out today:
 *  - [HeroState.NotCheckedIn]  → invite to clock in
 *  - [HeroState.InProgress]    → clocked in, day in motion (arc shows the live "now")
 *  - [HeroState.Completed]     → clocked out, day closed
 *
 * The day-arc is the signature: a slim Masuk → now → Pulang rail so presence reads
 * as a moment in the school day, not just two loose numbers.
 */
@Composable
fun AttendanceHeroCard(
    attendance: Attendance?,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val checkedIn = attendance?.checkInAt != null
    val checkedOut = attendance?.checkOutAt != null

    val state = when {
        isLoading -> HeroState.Loading
        !checkedIn -> HeroState.NotCheckedIn
        !checkedOut -> HeroState.InProgress
        else -> HeroState.Completed
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        onClick = onClick
    ) {
        if (state == HeroState.Loading) {
            HeroLoading()
            return@Card
        }

        Column(modifier = Modifier.padding(20.dp)) {
            // Eyebrow + status pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PRESENSI HARI INI",
                    fontFamily = CustomFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = TextSecondaryLight
                )
                StatusPill(state = state, status = attendance?.status)
            }

            Spacer(modifier = Modifier.height(18.dp))

            // The two anchors of the day
            Row(verticalAlignment = Alignment.Bottom) {
                TimeColumn(
                    label = "Masuk",
                    time = attendance?.checkInAt.toClockTime(),
                    active = checkedIn,
                    accent = Success
                )
                Spacer(modifier = Modifier.width(28.dp))
                TimeColumn(
                    label = "Keluar",
                    time = attendance?.checkOutAt.toClockTime(),
                    active = checkedOut,
                    accent = Primary
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Signature: the day-arc
            DayArc(checkedIn = checkedIn, checkedOut = checkedOut)

            // Out-of-zone note, only when relevant
            if (attendance?.checkInIsOutOfZone == true || attendance?.checkOutIsOutOfZone == true) {
                Spacer(modifier = Modifier.height(14.dp))
                OutOfZoneChip()
            }

            Spacer(modifier = Modifier.height(18.dp))

            // One clear next action, colored by state
            HeroAction(state = state)
        }
    }
}

private enum class HeroState { Loading, NotCheckedIn, InProgress, Completed }

// region Time column
@Composable
private fun TimeColumn(
    label: String,
    time: String,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (active) accent else TextDisabledLight.copy(alpha = 0.4f))
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondaryLight
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = time,
            fontFamily = CustomFontFamily,
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1).sp,
            color = if (active) TextPrimaryLight else TextDisabledLight
        )
    }
}
// endregion

// region Day-arc (signature)
@Composable
private fun DayArc(
    checkedIn: Boolean,
    checkedOut: Boolean,
    modifier: Modifier = Modifier
) {
    val successColor = Success
    val trackColor = DividerLight

    val targetProgress = when {
        checkedOut -> 1f
        checkedIn -> 0.5f
        else -> 0f
    }
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(700),
        label = "arc_progress"
    )

    val pulseTransition = rememberInfiniteTransition(label = "arc_pulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arc_pulse_value"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
        ) {
            val y = size.height / 2f
            val node = 7.dp.toPx()
            val left = node
            val right = size.width - node
            val stroke = 3.dp.toPx()
            val nowX = left + (right - left) * progress.coerceIn(0f, 1f)

            // Base rail
            drawLine(
                color = trackColor,
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            // Travelled portion
            if (progress > 0f) {
                drawLine(
                    color = successColor,
                    start = Offset(left, y),
                    end = Offset(nowX, y),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }

            // Masuk node
            drawNode(Offset(left, y), filled = checkedIn, color = successColor, radius = node)
            // Pulang node
            drawNode(Offset(right, y), filled = checkedOut, color = successColor, radius = node)

            // Live "now" marker — only while the day is in motion
            if (checkedIn && !checkedOut) {
                drawCircle(
                    color = successColor.copy(alpha = 0.18f * (1f - pulse)),
                    radius = node * (1.3f + pulse * 0.9f),
                    center = Offset(nowX, y)
                )
                drawCircle(color = Color.White, radius = node * 0.95f, center = Offset(nowX, y))
                drawCircle(color = successColor, radius = node * 0.5f, center = Offset(nowX, y))
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Masuk",
                fontFamily = CustomFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = TextDisabledLight
            )
            Text(
                text = when {
                    checkedOut -> "Selesai"
                    checkedIn -> "Sedang berlangsung"
                    else -> "Belum dimulai"
                },
                fontFamily = CustomFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (checkedIn) Success else TextDisabledLight
            )
            Text(
                text = "Pulang",
                fontFamily = CustomFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = TextDisabledLight
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNode(
    center: Offset,
    filled: Boolean,
    color: Color,
    radius: Float
) {
    if (filled) {
        drawCircle(color = color, radius = radius, center = center)
    } else {
        drawCircle(color = Color.White, radius = radius, center = center)
        drawCircle(
            color = color.copy(alpha = 0.35f),
            radius = radius,
            center = center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5.dp.toPx())
        )
    }
}
// endregion

// region Status pill
@Composable
private fun StatusPill(state: HeroState, status: AttendanceStatus?) {
    val (label, color) = when {
        state == HeroState.NotCheckedIn -> "Belum presensi" to Secondary
        status != null -> status.label to status.pillColor()
        state == HeroState.Completed -> "Selesai" to Success
        else -> "Berlangsung" to Info
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            fontFamily = CustomFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

@Composable
private fun AttendanceStatus.pillColor(): Color = when (this) {
    AttendanceStatus.PRESENT -> Success
    AttendanceStatus.LATE -> Warning
    AttendanceStatus.ABSENT -> com.android.core.designsystem.theme.Error
    AttendanceStatus.SICK -> Info
    AttendanceStatus.PERMISSION -> Info
    AttendanceStatus.BUSINESS_TRIP -> Secondary
    AttendanceStatus.HOLIDAY -> Secondary
}
// endregion

// region Action
@Composable
private fun HeroAction(state: HeroState) {
    val label: String
    val icon: Int
    val bg: Color
    val fg: Color

    when (state) {
        HeroState.NotCheckedIn -> {
            label = "Presensi Masuk"
            icon = R.drawable.ic_arrow_forward_24
            bg = Primary
            fg = Color.White
        }
        HeroState.InProgress -> {
            label = "Presensi Keluar"
            icon = R.drawable.ic_arrow_forward_24
            bg = Primary
            fg = Color.White
        }
        else -> {
            label = "Presensi hari ini selesai"
            icon = R.drawable.ic_check_circle_24
            bg = Success.copy(alpha = 0.12f)
            fg = Success
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = CustomFontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = fg
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            painter = painterResource(id = icon),
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
    }
}
// endregion

// region Out-of-zone chip
@Composable
private fun OutOfZoneChip() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Warning.copy(alpha = 0.10f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_location_24),
            contentDescription = null,
            tint = Warning,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Presensi tercatat di luar zona sekolah",
            fontFamily = CustomFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = Warning
        )
    }
}
// endregion

// region Loading
@Composable
private fun HeroLoading() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            color = Primary,
            strokeWidth = 2.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "Memuat presensi hari ini…",
            fontFamily = CustomFontFamily,
            fontSize = 14.sp,
            color = TextSecondaryLight
        )
    }
}
// endregion

// region Time formatting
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
// endregion

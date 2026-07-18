package com.android.coreapp.ui.screen.home.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.components.shimmerEffect
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Secondary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.feature.attendance.domain.model.Attendance
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Beranda attendance summary (Figma "Presensi Hari Ini"): date pill + two time
 * tiles (Masuk/Pulang), a progress rail, and per-tile status. State reads from
 * [Attendance.checkInAt]/[Attendance.checkOutAt]; clock-in itself lives on the
 * bottom-nav QR action, so this card has no in-card CTA.
 */
@Composable
fun AttendanceTodayCard(
    attendance: Attendance?,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val checkedIn = attendance?.checkInAt != null
    val checkedOut = attendance?.checkOutAt != null

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        onClick = onClick
    ) {
        if (isLoading && attendance == null) {
            AttendanceLoading()
            return@Card
        }

        Column(modifier = Modifier.padding(18.dp)) {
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
                DatePill()
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                TimeTile(
                    modifier = Modifier.weight(1f),
                    label = "Masuk",
                    time = attendance?.checkInAt.toClockTime(),
                    active = checkedIn,
                    iconRes = R.drawable.ic_sign_in_fill_24
                )
                Spacer(modifier = Modifier.width(12.dp))
                TimeTile(
                    modifier = Modifier.weight(1f),
                    label = "Pulang",
                    time = attendance?.checkOutAt.toClockTime(),
                    active = checkedOut,
                    iconRes = R.drawable.ic_sign_out_fill_24
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            AttendanceProgress(checkedIn = checkedIn, checkedOut = checkedOut)

            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                StatusText(
                    modifier = Modifier.weight(1f),
                    text = if (checkedIn) (attendance?.status?.label ?: "Hadir") else "--",
                    active = checkedIn
                )
                Spacer(modifier = Modifier.width(12.dp))
                StatusText(
                    modifier = Modifier.weight(1f),
                    text = if (checkedOut) "Selesai" else "--",
                    active = checkedOut
                )
            }

            if (attendance?.checkInIsOutOfZone == true || attendance?.checkOutIsOutOfZone == true) {
                Spacer(modifier = Modifier.height(12.dp))
                OutOfZoneNote()
            }
        }
    }
}

@Composable
private fun DatePill() {
    val dateText = remember {
        SimpleDateFormat("EEEE, dd MMM", Locale("id", "ID")).format(Date())
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Secondary.copy(alpha = 0.10f))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = dateText,
            fontFamily = CustomFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight
        )
    }
}

@Composable
private fun TimeTile(
    label: String,
    time: String,
    active: Boolean,
    iconRes: Int,
    modifier: Modifier = Modifier
) {
    val accent = if (active) Success else TextDisabledLight
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (active) Success.copy(alpha = 0.12f) else Secondary.copy(alpha = 0.08f)
            )
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if (active) TextSecondaryLight else TextDisabledLight
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = time,
            fontFamily = CustomFontFamily,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.5).sp,
            color = if (active) TextPrimaryLight else TextDisabledLight
        )
    }
}

@Composable
private fun AttendanceProgress(checkedIn: Boolean, checkedOut: Boolean) {
    val target = when {
        checkedOut -> 1f
        checkedIn -> 0.5f
        else -> 0f
    }
    val progress by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(600),
        label = "attendance_progress"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(50))
            .background(DividerLight)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(Success)
        )
    }
}

@Composable
private fun StatusText(text: String, active: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        fontFamily = CustomFontFamily,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (active) Success else TextDisabledLight,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun OutOfZoneNote() {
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

@Composable
private fun AttendanceLoading() {
    Column(modifier = Modifier.padding(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .shimmerEffect()
            )
            Box(
                modifier = Modifier
                    .width(80.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(50))
                    .shimmerEffect()
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .shimmerEffect()
            )
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .shimmerEffect()
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .shimmerEffect()
        )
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

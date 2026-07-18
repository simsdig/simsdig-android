package com.android.coreapp.ui.screen.home.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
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

@Composable
fun AttendanceStatusWidget(
    attendance: Attendance?,
    isLoading: Boolean,
    errorMessage: String?,
    onClick: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        onClick = onClick
    ) {
        AnimatedContent(
            targetState = when {
                isLoading -> WidgetState.Loading
                errorMessage != null -> WidgetState.Error
                attendance == null -> WidgetState.Empty
                else -> WidgetState.Data
            },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "attendance_widget"
        ) { state ->
            when (state) {
                WidgetState.Loading -> LoadingContent()
                WidgetState.Error -> ErrorContent(
                    message = errorMessage ?: "Gagal memuat data",
                    onRetry = onRetry
                )
                WidgetState.Empty -> EmptyContent()
                WidgetState.Data -> {
                    val data = attendance ?: return@AnimatedContent
                    DataContent(attendance = data)
                }
            }
        }
    }
}

private enum class WidgetState { Loading, Error, Empty, Data }

// region Loading
@Composable
private fun LoadingContent() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            color = Primary,
            strokeWidth = 2.dp
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "Memuat status presensi...",
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            color = TextSecondaryLight
        )
    }
}
// endregion

// region Error
@Composable
private fun ErrorContent(message: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_warning_24),
            contentDescription = null,
            tint = Error,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = message,
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            color = TextSecondaryLight,
            modifier = Modifier.weight(1f)
        )
        Card(
            onClick = onRetry,
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = Primary)
        ) {
            Text(
                text = "Coba Lagi",
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}
// endregion

// region Empty
@Composable
private fun EmptyContent() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Presensi Hari Ini",
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight
            )
            Icon(
                painter = painterResource(id = R.drawable.ic_arrow_forward_24),
                contentDescription = "Lihat detail",
                tint = TextDisabledLight,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Time blocks - clean Gojek style
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Clock In
            TimeBlock(
                label = "Masuk",
                time = "--:--",
                isActive = false,
                modifier = Modifier.weight(1f)
            )

            // Divider
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(40.dp)
                    .background(TextDisabledLight.copy(alpha = 0.2f))
            )

            // Clock Out
            TimeBlock(
                label = "Keluar",
                time = "--:--",
                isActive = false,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Tap hint
        Text(
            text = "Tap untuk mulai presensi",
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            color = Primary,
            fontWeight = FontWeight.Medium
        )
    }
}
// endregion

// region Data
@Composable
private fun DataContent(attendance: Attendance) {
    val checkInTime = attendance.checkInAt?.formatIsoToLocalTime()
    val checkOutTime = attendance.checkOutAt?.formatIsoToLocalTime()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        // Header + status
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Presensi Hari Ini",
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                attendance.status?.let { status ->
                    StatusLabel(status = status)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    painter = painterResource(id = R.drawable.ic_arrow_forward_24),
                    contentDescription = "Lihat detail",
                    tint = TextDisabledLight,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Time blocks
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TimeBlock(
                label = "Masuk",
                time = checkInTime ?: "--:--",
                isActive = checkInTime != null,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(40.dp)
                    .background(TextDisabledLight.copy(alpha = 0.2f))
            )

            TimeBlock(
                label = "Keluar",
                time = checkOutTime ?: "--:--",
                isActive = checkOutTime != null,
                modifier = Modifier.weight(1f)
            )
        }

        // Out-of-zone warning
        if (attendance.checkInIsOutOfZone == true || attendance.checkOutIsOutOfZone == true) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Warning.copy(alpha = 0.08f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_location_24),
                    contentDescription = null,
                    tint = Warning,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Di luar zona area",
                    fontFamily = CustomFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Warning
                )
            }
        }
    }
}
// endregion

// region Components
@Composable
private fun TimeBlock(
    label: String,
    time: String,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontFamily = CustomFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = time,
            fontFamily = CustomFontFamily,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = if (isActive) TextPrimaryLight else TextDisabledLight
        )
    }
}

@Composable
private fun StatusLabel(status: AttendanceStatus) {
    val color = getStatusColor(status)

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.1f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = status.label,
            fontFamily = CustomFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

@Composable
private fun getStatusColor(status: AttendanceStatus): Color {
    return when (status) {
        AttendanceStatus.PRESENT -> Success
        AttendanceStatus.LATE -> Warning
        AttendanceStatus.ABSENT -> Error
        AttendanceStatus.SICK -> Info
        AttendanceStatus.PERMISSION -> Info
        AttendanceStatus.BUSINESS_TRIP -> Secondary
        AttendanceStatus.HOLIDAY -> Secondary
    }
}
// endregion

// region Utilities
private fun String.formatIsoToLocalTime(): String? {
    return try {
        val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
        inputFormat.timeZone = TimeZone.getTimeZone("UTC")
        val outputFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        outputFormat.timeZone = TimeZone.getDefault()
        val date = inputFormat.parse(this)
        date?.let { outputFormat.format(it) }
    } catch (e: Exception) {
        try {
            val fallbackFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault())
            fallbackFormat.timeZone = TimeZone.getTimeZone("UTC")
            val outputFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
            outputFormat.timeZone = TimeZone.getDefault()
            val date = fallbackFormat.parse(this)
            date?.let { outputFormat.format(it) }
        } catch (e2: Exception) {
            null
        }
    }
}
// endregion

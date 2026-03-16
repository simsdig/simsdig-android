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
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Info
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.Secondary
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.TextDisabledLight
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.coreapp.ui.theme.Warning
import com.android.domain.model.attendance.AttendanceSummary

@Composable
fun AttendanceSummaryWidget(
    summary: AttendanceSummary?,
    isLoading: Boolean,
    errorMessage: String?,
    showBusinessTrip: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        AnimatedContent(
            targetState = when {
                isLoading -> SummaryState.Loading
                errorMessage != null -> SummaryState.Error
                summary == null -> SummaryState.Empty
                else -> SummaryState.Data
            },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "summary_widget"
        ) { state ->
            when (state) {
                SummaryState.Loading -> SummaryLoadingContent()
                SummaryState.Error -> SummaryErrorContent(
                    message = errorMessage ?: "Gagal memuat data",
                    onRetry = onRetry
                )
                SummaryState.Empty -> SummaryEmptyContent()
                SummaryState.Data -> {
                    val data = summary ?: return@AnimatedContent
                    SummaryDataContent(
                        summary = data,
                        showBusinessTrip = showBusinessTrip
                    )
                }
            }
        }
    }
}

private enum class SummaryState { Loading, Error, Empty, Data }

// region Loading State
@Composable
private fun SummaryLoadingContent() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(24.dp),
            color = Primary,
            strokeWidth = 2.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "Memuat ringkasan...",
            fontFamily = CustomFontFamily,
            fontSize = 14.sp,
            color = TextSecondaryLight
        )
    }
}
// endregion

// region Error State
@Composable
private fun SummaryErrorContent(message: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Error.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_warning_24),
                contentDescription = null,
                tint = Error,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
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

// region Empty State
@Composable
private fun SummaryEmptyContent() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp)
    ) {
        Text(
            text = "Ringkasan Bulan Ini",
            fontFamily = CustomFontFamily,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimaryLight
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Belum ada data ringkasan",
            fontFamily = CustomFontFamily,
            fontSize = 14.sp,
            color = TextSecondaryLight
        )
    }
}
// endregion

// region Data State
@Composable
private fun SummaryDataContent(
    summary: AttendanceSummary,
    showBusinessTrip: Boolean
) {
    // Calculate recorded days
    val recordedDays = summary.present + summary.late + summary.permit + 
                       summary.sick + summary.absent + summary.businessTrip
    
    // Calculate days not yet recorded (add to absent)
    val unrecordedDays = (summary.total - recordedDays).coerceAtLeast(0)
    val totalAbsent = summary.absent + unrecordedDays
    
    // Calculate attendance percentage
    val attendancePercentage = if (summary.total > 0) {
        ((summary.present.toFloat() / summary.total) * 100).toInt()
    } else {
        0
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Attendance Percentage
        Text(
            text = "$attendancePercentage%",
            fontFamily = CustomFontFamily,
            fontSize = 48.sp,
            fontWeight = FontWeight.Bold,
            color = Success
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Title
        Text(
            text = "Kehadiran",
            fontFamily = CustomFontFamily,
            fontSize = 14.sp,
            color = TextSecondaryLight
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Divider
        Box(
            modifier = Modifier
                .fillMaxWidth(0.5f)
                .height(1.dp)
                .background(TextSecondaryLight.copy(alpha = 0.2f))
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Statistics in horizontal row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatItem(
                label = "Hadir",
                count = summary.present,
                color = Success,
                modifier = Modifier.weight(1f)
            )
            StatItem(
                label = "Izin",
                count = summary.permit,
                color = Primary,
                modifier = Modifier.weight(1f)
            )
            StatItem(
                label = "Alpha",
                count = totalAbsent,
                color = Error,
                modifier = Modifier.weight(1f)
            )
            if (showBusinessTrip) {
                StatItem(
                    label = "Dinas",
                    count = summary.businessTrip,
                    color = Warning,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
// endregion

// region Stat Item (Vertical Card)
@Composable
private fun StatItem(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(
                color = color.copy(alpha = 0.08f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = count.toString(),
            fontFamily = CustomFontFamily,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            color = TextSecondaryLight
        )
    }
}
// endregion

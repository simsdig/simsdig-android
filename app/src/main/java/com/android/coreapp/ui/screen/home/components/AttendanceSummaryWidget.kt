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
import androidx.compose.foundation.layout.fillMaxSize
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
import com.android.coreapp.ui.theme.BackgroundDefaultLight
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
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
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
            .padding(24.dp),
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
            .padding(24.dp),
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
            .padding(24.dp)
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
            .padding(24.dp)
    ) {
        Text(
            text = "Ringkasan Bulan Ini",
            fontFamily = CustomFontFamily,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryLight
        )
        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Circular Progress
            Box(
                modifier = Modifier.size(100.dp),
                contentAlignment = Alignment.Center
            ) {
                // Background Track
                CircularProgressIndicator(
                    progress = { 1f },
                    modifier = Modifier.fillMaxSize(),
                    color = BackgroundDefaultLight,
                    strokeWidth = 10.dp,
                    trackColor = Color.Transparent
                )
                // Actual Progress
                CircularProgressIndicator(
                    progress = { attendancePercentage / 100f },
                    modifier = Modifier.fillMaxSize(),
                    color = Success,
                    strokeWidth = 10.dp,
                    trackColor = Color.Transparent
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$attendancePercentage%",
                        fontFamily = CustomFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimaryLight
                    )
                }
            }
            
            // Right: Compact Vertical Stats
            Column(
                modifier = Modifier.padding(start = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompactStatRow(
                    label = "Hadir",
                    count = summary.present,
                    color = Success
                )
                CompactStatRow(
                    label = "Izin",
                    count = summary.permit + summary.sick,
                    color = Primary
                )
                CompactStatRow(
                    label = "Alpha",
                    count = totalAbsent,
                    color = Error
                )
                if (showBusinessTrip) {
                    CompactStatRow(
                        label = "Dinas",
                        count = summary.businessTrip,
                        color = Warning
                    )
                }
            }
        }
    }
}
// endregion

// region Stat Row (Compact Layout)
@Composable
private fun CompactStatRow(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(color, CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondaryLight
            )
        }
        Text(
            text = "$count Hari",
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryLight
        )
    }
}
// endregion

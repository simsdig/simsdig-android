package com.android.feature.attendance.ui.history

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.attendance.R
import com.android.feature.attendance.ui.components.TopBarGeneral
import com.android.feature.attendance.ui.components.MonthYearPicker
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.feature.attendance.util.DateUtils
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceRecord
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@Composable
fun AttendanceHistoryContent(
    uiState: AttendanceHistoryUiState,
    onMonthYearChanged: (month: Int, year: Int) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopBarGeneral(
                title = "Riwayat Presensi",
                onBackClick = onNavigateBack
            )
        },
        containerColor = BackgroundDefaultLight
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            MonthYearPicker(
                selectedMonth = uiState.selectedMonth,
                selectedYear = uiState.selectedYear,
                onMonthYearChanged = { month, year ->
                    onMonthYearChanged(month, year)
                },
                modifier = Modifier.padding(bottom = 16.dp)
            )

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(32.dp),
                            color = Primary,
                            strokeWidth = 3.dp
                        )
                    }
                }

                !uiState.historyError.isNullOrBlank() && uiState.attendanceRecords.isEmpty() -> {
                    HistoryErrorCard(
                        message = uiState.historyError,
                        onRetry = { onRefresh() }
                    )
                }

                uiState.attendanceRecords.isEmpty() -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Text(
                            text = "Belum ada riwayat presensi\nuntuk periode ini",
                            fontFamily = CustomFontFamily,
                            fontSize = 14.sp,
                            color = TextSecondaryLight,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp)
                        )
                    }
                }

                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        uiState.attendanceRecords.forEachIndexed { index, record ->
                            AttendanceHistoryItem(record = record)

                            if (index == uiState.attendanceRecords.lastIndex - 2
                                && !uiState.isEndReached
                                && !uiState.isLoadingMore
                            ) {
                                LaunchedEffect(uiState.attendanceRecords.size) {
                                    onLoadMore()
                                }
                            }
                        }

                        if (uiState.isLoadingMore) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Primary,
                                    strokeWidth = 2.dp
                                )
                            }
                        }

                        if (uiState.isEndReached && uiState.attendanceRecords.isNotEmpty()) {
                            Text(
                                text = "Semua riwayat telah ditampilkan",
                                fontFamily = CustomFontFamily,
                                fontSize = 12.sp,
                                color = TextSecondaryLight,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AttendanceHistoryItem(
    record: AttendanceRecord,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_calendar_24),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = Primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = DateUtils.formatDate(DateUtils.parseIsoToMillis(record.date)),
                        fontFamily = CustomFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimaryLight
                    )
                }

                OutcomeBadge(outcome = record.outcome)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClockTimeCard(
                    label = "Masuk",
                    time = record.checkInAt?.extractDisplayTime(),
                    memo = if (record.isLate) "Terlambat ${record.lateMinutes} menit" else null,
                    accentColor = Success,
                    modifier = Modifier.weight(1f)
                )

                ClockTimeCard(
                    label = "Keluar",
                    time = record.checkOutAt?.extractDisplayTime(),
                    memo = if (record.isEarlyLeave) "Pulang cepat ${record.earlyLeaveMinutes} menit" else null,
                    accentColor = Primary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!record.note.isNullOrBlank()) {
                Text(
                    text = record.note,
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    fontStyle = FontStyle.Italic,
                    color = TextSecondaryLight.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun ClockTimeCard(
    label: String,
    time: String?,
    memo: String?,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(accentColor.copy(alpha = 0.06f))
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(id = R.drawable.ic_time_24),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = accentColor
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontFamily = CustomFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondaryLight
            )
        }
        Text(
            text = time ?: "--:--",
            fontFamily = CustomFontFamily,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = if (time != null) TextPrimaryLight else TextSecondaryLight.copy(alpha = 0.5f),
            modifier = Modifier.padding(top = 2.dp)
        )
        if (!memo.isNullOrBlank()) {
            Text(
                text = memo,
                fontFamily = CustomFontFamily,
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                color = TextSecondaryLight.copy(alpha = 0.7f),
                maxLines = 2,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun HistoryErrorCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Error.copy(alpha = 0.06f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_error_24),
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = Error
            )
            Text(
                text = "Gagal memuat riwayat",
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight
            )
            Text(
                text = message,
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                color = TextSecondaryLight,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primary),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_refresh_24),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Coba Lagi",
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun OutcomeBadge(
    outcome: AttendanceOutcome,
    modifier: Modifier = Modifier
) {
    val (bgColor, textColor, label) = when (outcome) {
        AttendanceOutcome.PRESENT -> Triple(Success.copy(alpha = 0.12f), Success, "Hadir")
        AttendanceOutcome.EXCUSED -> Triple(Info.copy(alpha = 0.12f), Info, "Izin")
        AttendanceOutcome.ABSENT -> Triple(Error.copy(alpha = 0.12f), Error, "Alpha")
        AttendanceOutcome.PENDING -> Triple(Warning.copy(alpha = 0.12f), Warning, "Menunggu")
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = textColor
        )
    }
}

private fun String.extractDisplayTime(): String? {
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

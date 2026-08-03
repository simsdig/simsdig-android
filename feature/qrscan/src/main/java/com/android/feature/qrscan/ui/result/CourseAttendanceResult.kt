package com.android.feature.qrscan.ui.result

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.BackgroundGreyLight
import com.android.core.designsystem.theme.Success
import com.android.feature.qrscan.domain.model.QrScanResult
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The `ca` (course attendance) result: which class, which meeting, and what got recorded.
 *
 * Lives here rather than in the scanner so the screen itself stays feature-agnostic — this file is
 * the whole of what the app knows about attendance QR codes.
 */
@Composable
internal fun CourseAttendanceResult(
    result: QrScanResult.CourseAttendance,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        ResultHeader(
            icon = Icons.Filled.CheckCircle,
            tint = Success,
            title = "Presensi tercatat",
            message = "Kehadiran Anda sudah dikirim ke guru.",
        )

        Spacer(modifier = Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(color = BackgroundGreyLight, shape = RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ResultDetailRow(
                icon = Icons.Filled.MenuBook,
                label = "Kelas",
                value = result.courseTitle,
            )
            result.date?.let { date ->
                ResultDetailRow(
                    icon = Icons.Filled.CalendarMonth,
                    label = "Pertemuan",
                    value = date.format(MEETING_DATE_FORMAT),
                )
            }
            ResultDetailRow(
                icon = Icons.Filled.HowToReg,
                label = "Status",
                value = result.status.label,
            )
        }
    }
}

private val MEETING_DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale("id", "ID"))

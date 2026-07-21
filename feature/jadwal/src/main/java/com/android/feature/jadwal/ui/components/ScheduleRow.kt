package com.android.feature.jadwal.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.jadwal.domain.model.ScheduleEntry

/**
 * One timetable slot card: a time column (start/end), then subject + teacher + class.
 */
@Composable
fun ScheduleRow(
    entry: ScheduleEntry,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BackgroundPaperLight)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TimeColumn(start = entry.startTime, end = entry.endTime)

        Spacer(modifier = Modifier.width(12.dp))

        Box(
            modifier = Modifier
                .width(3.dp)
                .height(44.dp)
                .clip(RoundedCornerShape(50))
                .background(Primary.copy(alpha = 0.5f)),
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.subjectName,
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = buildString {
                    append(entry.teacherName ?: "Tanpa guru")
                    append(" • ")
                    append(entry.className)
                },
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                color = TextSecondaryLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            entry.subjectCode?.let { code ->
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = code,
                    fontFamily = CustomFontFamily,
                    fontSize = 11.sp,
                    color = TextSecondaryLight,
                )
            }
        }
    }
}

@Composable
private fun TimeColumn(start: String, end: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.width(48.dp),
    ) {
        Text(
            text = start.ifBlank { "--:--" },
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Primary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = end.ifBlank { "--:--" },
            fontFamily = CustomFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
        )
    }
}

package com.android.feature.calendar.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.ui.util.CalendarDateUtils
import java.time.LocalDate
import java.time.YearMonth

/**
 * A month card: Sunday-first weekday header + a 6×7 day grid. Days with entries show up to three
 * colored dots (one per distinct type present) and are tappable; holidays render their number red.
 */
@Composable
fun MonthCalendarGrid(
    month: YearMonth,
    entriesByDate: Map<LocalDate, List<CalendarEntry>>,
    today: LocalDate,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cells = remember(month) { CalendarDateUtils.buildMonthGrid(month) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(BackgroundPaperLight)
            .padding(horizontal = 12.dp, vertical = 16.dp),
    ) {
        // Weekday header (Sunday tinted red like the Sunday column).
        Row(modifier = Modifier.fillMaxWidth()) {
            CalendarDateUtils.weekdayHeaders.forEachIndexed { index, label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (index == 0) Error else TextSecondaryLight,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEachIndexed { columnIndex, date ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (date != null) {
                            DayCell(
                                date = date,
                                entries = entriesByDate[date].orEmpty(),
                                isToday = date == today,
                                isSunday = columnIndex == 0,
                                onClick = { onDayClick(date) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    entries: List<CalendarEntry>,
    isToday: Boolean,
    isSunday: Boolean,
    onClick: () -> Unit,
) {
    val hasEntries = entries.isNotEmpty()
    val isHoliday = entries.any { it.type.isHoliday }

    val numberColor: Color = when {
        isToday -> Color.White
        isHoliday || isSunday -> Error
        else -> TextPrimaryLight
    }

    // Distinct types present that day, in a stable order, capped at three dots.
    val dotColors = entries
        .map { it.type }
        .distinct()
        .take(3)
        .map { markerColor(it) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(if (isToday) Modifier.background(Primary) else Modifier)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = hasEntries,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = date.dayOfMonth.toString(),
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                fontWeight = if (isToday || hasEntries) FontWeight.SemiBold else FontWeight.Normal,
                color = numberColor,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                dotColors.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (isToday) Color.White else color),
                    )
                }
            }
        }
    }
}

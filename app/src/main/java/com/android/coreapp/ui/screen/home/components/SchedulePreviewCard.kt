package com.android.coreapp.ui.screen.home.components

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Secondary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.coreapp.R
import com.android.coreapp.ui.components.shimmerEffect
import com.android.feature.jadwal.domain.model.ScheduleEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Beranda widget "Jadwal" (square, matches iOS SchedulePreviewCard, simplified for Android since
 * the Jadwal Pelajaran timetable has no location/participants): header + today's class periods,
 * adaptive to how many periods remain/exist today.
 */
@Composable
fun SchedulePreviewCard(
    entries: List<ScheduleEntry>,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SquareCard(modifier = modifier, onClick = onClick) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ScheduleHeader()
            Spacer(modifier = Modifier.height(10.dp))

            when {
                isLoading && entries.isEmpty() -> ScheduleLoading()
                entries.isEmpty() -> Text(
                    text = "Tidak ada agenda",
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    color = TextSecondaryLight
                )
                else -> {
                    val nowMinutes = remember { currentMinutesOfDay() }
                    val nearest = nearestEntry(entries, nowMinutes)
                    val isNow = nearest != null && isOngoing(nearest, nowMinutes)

                    StatusPill(
                        text = if (isNow) "Sekarang" else nearest?.startTime?.ifBlank { "--:--" } ?: "--:--",
                        emphasized = isNow
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    if (entries.size == 1) {
                        SingleEntryBody(entries.first())
                    } else {
                        MultiEntryBody(entries)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleHeader() {
    val headerText = remember {
        SimpleDateFormat("EEE d", Locale("id", "ID")).format(Date())
            .replaceFirstChar { it.uppercase() }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = headerText,
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimaryLight
        )
        Icon(
            painter = painterResource(id = R.drawable.ic_calendar_blank_fill_24),
            contentDescription = null,
            tint = TextSecondaryLight,
            modifier = Modifier.height(16.dp)
        )
    }
}

@Composable
private fun StatusPill(text: String, emphasized: Boolean) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (emphasized) Primary else DividerLight)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            fontFamily = CustomFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (emphasized) Color.White else TextSecondaryLight
        )
    }
}

@Composable
private fun SingleEntryBody(entry: ScheduleEntry) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(50))
                .background(scheduleAccent(0))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = entry.subjectName,
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = entry.teacherName ?: entry.className,
                fontFamily = CustomFontFamily,
                fontSize = 11.sp,
                color = TextSecondaryLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MultiEntryBody(entries: List<ScheduleEntry>) {
    val shown = entries.take(2)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            shown.forEachIndexed { index, _ ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(scheduleAccent(index))
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${entries.size} agenda",
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimaryLight
        )
        Spacer(modifier = Modifier.height(4.dp))
        shown.forEach { entry ->
            Text(
                text = entry.subjectName,
                fontFamily = CustomFontFamily,
                fontSize = 11.sp,
                color = TextSecondaryLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ScheduleLoading() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
            .clip(RoundedCornerShape(4.dp))
            .shimmerEffect()
    )
}

/** Deterministic accent per color-bar so multi-period days read as varied. */
@Composable
private fun scheduleAccent(index: Int): Color {
    val palette = listOf(Primary, Info, Success, Warning, Secondary)
    return palette[index % palette.size]
}

private fun currentMinutesOfDay(): Int {
    val calendar = Calendar.getInstance()
    return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
}

/** Parses a "HH:mm" string into minutes-since-midnight, or null if blank/unparseable. */
private fun String?.toMinutesOrNull(): Int? {
    if (this.isNullOrBlank()) return null
    val parts = split(":")
    if (parts.size != 2) return null
    val hour = parts[0].toIntOrNull() ?: return null
    val minute = parts[1].toIntOrNull() ?: return null
    return hour * 60 + minute
}

private fun isOngoing(entry: ScheduleEntry, nowMinutes: Int): Boolean {
    val start = entry.startTime.toMinutesOrNull() ?: return false
    val end = entry.endTime.toMinutesOrNull() ?: return false
    return nowMinutes in start until end
}

/** The period happening now, else the next upcoming one, else the last one of the day. */
private fun nearestEntry(entries: List<ScheduleEntry>, nowMinutes: Int): ScheduleEntry? {
    entries.firstOrNull { isOngoing(it, nowMinutes) }?.let { return it }
    entries
        .filter { (it.startTime.toMinutesOrNull() ?: Int.MAX_VALUE) > nowMinutes }
        .minByOrNull { it.startTime.toMinutesOrNull() ?: Int.MAX_VALUE }
        ?.let { return it }
    return entries.lastOrNull()
}

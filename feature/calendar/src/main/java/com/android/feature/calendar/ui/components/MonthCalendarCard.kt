package com.android.feature.calendar.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.calendar.R
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.ui.util.CalendarFormat
import java.time.LocalDate
import java.time.YearMonth

/**
 * Figma "Card / Month": the month title with "Hari ini" and the two carets, the Monday-first
 * weekday row, the weeks of [month], and the legend.
 */
@Composable
internal fun MonthCalendarCard(
    month: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate?,
    kindsByDate: Map<LocalDate, Set<EntryKind>>,
    onDateClick: (LocalDate) -> Unit,
    onToday: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CalendarCard(modifier = modifier) {
        Column(modifier = Modifier.padding(start = Spacing.xs, end = Spacing.xs, top = Spacing.xs, bottom = Spacing.sm)) {
            MonthHeader(
                title = CalendarFormat.monthTitle(month),
                onToday = onToday,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
            )
            WeekdayRow()
            CalendarFormat.weeks(month).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { date ->
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                            if (date != null) {
                                DayCell(
                                    date = date,
                                    kinds = kindsByDate[date].orEmpty(),
                                    isToday = date == today,
                                    isSelected = date == selectedDate,
                                    onClick = { onDateClick(date) },
                                )
                            }
                        }
                    }
                }
            }
            Legend()
        }
    }
}

@Composable
private fun MonthHeader(
    title: String,
    onToday: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = HEADER_HEIGHT)
            .padding(start = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimaryLight,
        )
        TextAction(label = stringResource(R.string.calendar_today), onClick = onToday)
        CalendarIconButton(
            icon = R.drawable.ic_ph_caret_left,
            contentDescription = stringResource(R.string.calendar_previous_month),
            onClick = onPreviousMonth,
        )
        CalendarIconButton(
            icon = R.drawable.ic_ph_caret_right,
            contentDescription = stringResource(R.string.calendar_next_month),
            onClick = onNextMonth,
        )
    }
}

@Composable
private fun WeekdayRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = WEEKDAY_ROW_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A seventh of the card is narrow: at the largest font "Kam" would break across two lines,
        // so the label shrinks just enough to stay on one instead.
        CalendarFormat.weekdayHeaders.forEach { label ->
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondaryLight,
                textAlign = TextAlign.Center,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = WEEKDAY_MIN_FONT_SIZE, maxFontSize = MaterialTheme.typography.labelMedium.fontSize),
            )
        }
    }
}

/**
 * Figma "Calendar / Day": a 40dp circle, brand/primary when selected and the number in brand when
 * it is today, then one 6dp dot per kind on the date. The circle grows with the font rather than
 * clipping the number.
 */
@Composable
private fun DayCell(
    date: LocalDate,
    kinds: Set<EntryKind>,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val numberColor: Color = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        isToday -> Primary
        else -> TextPrimaryLight
    }
    val kindLabels = EntryKind.entries.filter { it in kinds }.map { stringResource(it.labelRes) }
    val description = (listOf(CalendarFormat.dayWithWeekday(date)) + kindLabels).joinToString(", ")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = DAY_CELL_HEIGHT)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = description
                selected = isSelected
            }
            .padding(vertical = Spacing.xxxs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xxxs),
    ) {
        Box(
            // The clip and the fill sit outside the square, so they draw on all of it.
            modifier = Modifier
                .clip(CircleShape)
                .then(if (isSelected) Modifier.background(Primary) else Modifier)
                .squareAtLeast(DAY_CIRCLE_SIZE),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = date.dayOfMonth.toString(), style = CustomTypography.rowBodyLarge, color = numberColor)
        }
        Row(
            modifier = Modifier.heightIn(min = MARKER_SIZE),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xxxs),
        ) {
            EntryKind.entries.filter { it in kinds }.forEach { kind -> Dot(color = kind.markerColor) }
        }
    }
}

@Composable
private fun Legend() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Spacing.sm, end = Spacing.sm, top = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EntryKind.entries.forEach { kind ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(LEGEND_DOT_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Dot(color = kind.markerColor)
                Text(text = stringResource(kind.labelRes), style = CustomTypography.rowCaption, color = TextSecondaryLight)
            }
        }
    }
}

@Composable
private fun Dot(color: Color) {
    Box(
        modifier = Modifier
            .size(MARKER_SIZE)
            .clip(CircleShape)
            .background(color),
    )
}

private val HEADER_HEIGHT = 48.dp
private val WEEKDAY_ROW_HEIGHT = 32.dp
private val DAY_CELL_HEIGHT = 52.dp
private val DAY_CIRCLE_SIZE = 40.dp
private val MARKER_SIZE = 6.dp
private val LEGEND_DOT_GAP = 6.dp

/** How far a weekday label may shrink to stay on one line; scaled by the font size like any sp. */
private val WEEKDAY_MIN_FONT_SIZE = 8.sp

/**
 * A square at least [min] on a side and as large as its content, so the circle drawn on it stays a
 * circle when a large font makes the number taller than 40dp.
 */
private fun Modifier.squareAtLeast(min: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    val side = maxOf(min.roundToPx(), placeable.width, placeable.height)
    layout(side, side) {
        placeable.place((side - placeable.width) / 2, (side - placeable.height) / 2)
    }
}

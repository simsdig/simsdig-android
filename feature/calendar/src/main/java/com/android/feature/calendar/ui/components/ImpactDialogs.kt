package com.android.feature.calendar.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.ErrorText
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.calendar.R
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.CalendarImpact
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.StatusCount

/** Figma `Confirm` ("Simpan libur hari ini?") in its own window. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SaveConfirmDialog(impact: CalendarImpact, onCancel: () -> Unit, onConfirm: () -> Unit) {
    BasicAlertDialog(onDismissRequest = onCancel) {
        SaveConfirmCard(impact = impact, onCancel = onCancel, onConfirm = onConfirm)
    }
}

/**
 * Asked only when the preview says the save needs it. Lists the statuses that will be deleted, the
 * people who will be recomputed, and that a holiday starting today cannot be cancelled once saved;
 * each part only when it applies.
 */
@Composable
internal fun SaveConfirmCard(
    impact: CalendarImpact,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CalendarDialogCard(
        title = stringResource(
            if (impact.startsToday) R.string.calendar_confirm_title_today else R.string.calendar_confirm_title,
        ),
        actions = listOf(
            DialogAction(stringResource(R.string.calendar_cancel), onClick = onCancel),
            DialogAction(stringResource(R.string.calendar_save), onClick = onConfirm),
        ),
        modifier = modifier,
    ) {
        if (impact.held.isNotEmpty()) {
            DialogText(
                stringResource(
                    if (impact.startsToday) R.string.calendar_confirm_held_today else R.string.calendar_confirm_held,
                ),
            )
            StatusCounts(impact.held)
        }
        if (impact.released.isNotEmpty()) {
            DialogText(releasedText(impact))
            StatusCounts(impact.released)
        }
        if (impact.startsToday) {
            DialogText(stringResource(R.string.calendar_confirm_starts_today))
        }
    }
}

/** Figma `Delete confirm` in its own window. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeleteConfirmDialog(
    entry: CalendarEntry,
    impact: CalendarImpact?,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    BasicAlertDialog(onDismissRequest = onCancel) {
        DeleteConfirmCard(entry = entry, impact = impact, onCancel = onCancel, onConfirm = onConfirm)
    }
}

/**
 * Always asked before a delete. A Libur says who has to attend again; the status breakdown appears
 * only when the delete reaches today or a past date, which is when people are recomputed.
 */
@Composable
internal fun DeleteConfirmCard(
    entry: CalendarEntry,
    impact: CalendarImpact?,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isHoliday = entry.kind == EntryKind.HOLIDAY
    CalendarDialogCard(
        title = stringResource(if (isHoliday) R.string.calendar_delete_holiday_title else R.string.calendar_delete_event_title),
        actions = listOf(
            DialogAction(stringResource(R.string.calendar_cancel), onClick = onCancel),
            DialogAction(stringResource(R.string.calendar_delete), color = ErrorText, onClick = onConfirm),
        ),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xxxs)) {
            Text(text = entry.title, style = MaterialTheme.typography.titleSmall, color = TextPrimaryLight)
            Text(text = entry.rangeWithTarget(), style = CustomTypography.rowBody, color = TextSecondaryLight)
        }
        if (isHoliday) {
            DialogText(attendAgainText(entry))
        }
        if (impact != null && impact.touchesPastOrToday && impact.released.isNotEmpty()) {
            DialogText(releasedText(impact))
            StatusCounts(impact.released)
        }
    }
}

@Composable
private fun attendAgainText(entry: CalendarEntry): String {
    val target = entry.target
    val range = !entry.isSingleDay
    return if (target == null || target.allGroups || target.groups.isEmpty()) {
        stringResource(if (range) R.string.calendar_delete_holiday_all_range else R.string.calendar_delete_holiday_all)
    } else {
        stringResource(
            if (range) R.string.calendar_delete_holiday_groups_range else R.string.calendar_delete_holiday_groups,
            target.groups.joinToString(", ") { it.name },
        )
    }
}

@Composable
private fun releasedText(impact: CalendarImpact): String =
    if (impact.releasedAbsent > 0) {
        pluralStringResource(R.plurals.calendar_impact_released, impact.releasedTotal, impact.releasedTotal, impact.releasedAbsent)
    } else {
        pluralStringResource(R.plurals.calendar_impact_released_no_absent, impact.releasedTotal, impact.releasedTotal)
    }

/** Figma "Counts": one row per status, its badge on the left and "214 orang" on the right. */
@Composable
private fun StatusCounts(counts: List<StatusCount>) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        counts.forEach { (status, count) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusBadge(label = stringResource(status.labelRes), tone = status.badgeTone)
                Text(
                    text = pluralStringResource(R.plurals.calendar_impact_people, count, count),
                    modifier = Modifier.weight(1f),
                    style = CustomTypography.rowBody,
                    color = TextPrimaryLight,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

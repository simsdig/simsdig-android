package com.android.feature.calendar.ui.components

import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.android.core.designsystem.theme.ErrorText
import com.android.feature.calendar.R
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.CalendarImpact
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.ui.util.CalendarFormat

/** Figma `Confirm` ("Simpan libur hari ini?") in its own window. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SaveConfirmDialog(impact: CalendarImpact, onCancel: () -> Unit, onConfirm: () -> Unit) {
    BasicAlertDialog(onDismissRequest = onCancel) {
        SaveConfirmCard(impact = impact, onCancel = onCancel, onConfirm = onConfirm)
    }
}

/**
 * Asked only when the preview says the save needs it. One paragraph, as the design writes it: the
 * statuses that will be deleted, the people who will be recomputed, and that a holiday starting
 * today cannot be cancelled once saved, each only when it applies.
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
        val sentences = buildList {
            if (impact.held.isNotEmpty()) {
                add(
                    stringResource(
                        if (impact.startsToday) R.string.calendar_confirm_held_today else R.string.calendar_confirm_held,
                        countsText(impact.held),
                    ),
                )
            }
            if (impact.released.isNotEmpty()) add(releasedText(impact))
            if (impact.startsToday) add(stringResource(R.string.calendar_confirm_starts_today))
        }
        DialogText(sentences.joinToString(" "))
    }
}

/** Figma `Delete confirm` in its own window. While the delete is out it takes no answer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeleteConfirmDialog(
    entry: CalendarEntry,
    impact: CalendarImpact?,
    isDeleting: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    BasicAlertDialog(onDismissRequest = { if (!isDeleting) onCancel() }) {
        DeleteConfirmCard(entry = entry, impact = impact, isDeleting = isDeleting, onCancel = onCancel, onConfirm = onConfirm)
    }
}

/**
 * Always asked before a delete: "<judul>, <tanggal>, akan dihapus dari kalender.", and who is
 * recomputed only when the delete reaches today or a past date.
 */
@Composable
internal fun DeleteConfirmCard(
    entry: CalendarEntry,
    impact: CalendarImpact?,
    isDeleting: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CalendarDialogCard(
        title = stringResource(
            if (entry.kind == EntryKind.HOLIDAY) R.string.calendar_delete_holiday_title else R.string.calendar_delete_event_title,
        ),
        actions = listOf(
            DialogAction(stringResource(R.string.calendar_cancel), enabled = !isDeleting, onClick = onCancel),
            DialogAction(stringResource(R.string.calendar_delete), color = ErrorText, enabled = !isDeleting, onClick = onConfirm),
        ),
        modifier = modifier,
    ) {
        val sentences = buildList {
            add(stringResource(R.string.calendar_delete_body, entry.title, CalendarFormat.range(entry.startDate, entry.endDate)))
            if (impact != null && impact.touchesPastOrToday && impact.released.isNotEmpty()) add(releasedText(impact))
        }
        DialogText(sentences.joinToString(" "))
    }
}

@Composable
private fun releasedText(impact: CalendarImpact): String =
    if (impact.releasedAbsent > 0) {
        pluralStringResource(R.plurals.calendar_impact_released, impact.releasedTotal, impact.releasedTotal, impact.releasedAbsent)
    } else {
        pluralStringResource(R.plurals.calendar_impact_released_no_absent, impact.releasedTotal, impact.releasedTotal)
    }

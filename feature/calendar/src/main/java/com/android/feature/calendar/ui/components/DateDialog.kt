package com.android.feature.calendar.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.calendar.R
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.ui.util.CalendarFormat
import java.time.LocalDate

/**
 * Figma "Day dialog": what a tap on a date with entries opens, in its own window, 24dp in from the
 * screen's sides. It replaces the list under the month and the detail page.
 */
@Composable
internal fun DateDialog(
    date: LocalDate,
    entries: List<CalendarEntry>,
    canEdit: (CalendarEntry) -> Boolean,
    canDelete: (CalendarEntry) -> Boolean,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        DateDialogCard(
            date = date,
            entries = entries,
            canEdit = canEdit,
            canDelete = canDelete,
            onEdit = onEdit,
            onDelete = onDelete,
            onClose = onDismiss,
            modifier = Modifier.padding(horizontal = Spacing.xl),
        )
    }
}

/**
 * The modal's card: the date as its title, every entry of the date with a divider between them,
 * and "Tutup". A manager gets the pencil on every entry, and the trash on each that can still be
 * deleted: a Libur that has started keeps only the pencil, which opens it locked to its title.
 */
@Composable
internal fun DateDialogCard(
    date: LocalDate,
    entries: List<CalendarEntry>,
    canEdit: (CalendarEntry) -> Boolean,
    canDelete: (CalendarEntry) -> Boolean,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CalendarDialogCard(
        title = CalendarFormat.dayWithWeekday(date),
        actions = listOf(DialogAction(stringResource(R.string.calendar_close), onClick = onClose)),
        modifier = modifier.fillMaxWidth(),
        maxWidth = DATE_DIALOG_MAX_WIDTH,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            entries.forEachIndexed { index, entry ->
                if (index > 0) HorizontalDivider(thickness = 1.dp, color = DividerLight)
                EntryItem(
                    entry = entry,
                    canEdit = canEdit(entry),
                    canDelete = canDelete(entry),
                    onEdit = { onEdit(entry.id) },
                    onDelete = { onDelete(entry.id) },
                )
            }
        }
    }
}

/** One entry: the title, the kind badge with the range, and "Berlaku untuk" for a Libur. */
@Composable
private fun EntryItem(
    entry: CalendarEntry,
    canEdit: Boolean,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(text = entry.title, style = MaterialTheme.typography.titleSmall, color = TextPrimaryLight)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                KindBadge(entry.kind)
                Text(
                    text = CalendarFormat.range(entry.startDate, entry.endDate),
                    style = CustomTypography.rowCaption,
                    color = TextSecondaryLight,
                )
            }
            entry.targetText()?.let { target ->
                Text(
                    text = stringResource(R.string.calendar_applies_to, target),
                    style = CustomTypography.rowCaption,
                    color = TextSecondaryLight,
                )
            }
        }
        if (canDelete) {
            CalendarIconButton(
                icon = R.drawable.ic_ph_trash,
                contentDescription = stringResource(R.string.calendar_delete),
                onClick = onDelete,
            )
        }
        if (canEdit) {
            CalendarIconButton(
                icon = R.drawable.ic_ph_pencil_simple,
                contentDescription = stringResource(R.string.calendar_edit),
                onClick = onEdit,
            )
        }
    }
}

/** M3's widest dialog; on a phone the 24dp side margins decide. */
private val DATE_DIALOG_MAX_WIDTH = 560.dp

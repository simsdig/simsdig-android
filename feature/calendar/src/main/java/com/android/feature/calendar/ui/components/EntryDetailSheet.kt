package com.android.feature.calendar.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.calendar.R
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.ui.util.CalendarFormat

/** Figma "Bottom sheet" of `Detail` and `View / Detail`, in its own window. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EntryDetailSheet(
    entry: CalendarEntry,
    canEdit: Boolean,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = BorderRadius.xxl, topEnd = BorderRadius.xxl),
        containerColor = BackgroundBodySolid,
        dragHandle = { SheetDragHandle() },
    ) {
        EntryDetailContent(
            entry = entry,
            canEdit = canEdit,
            canDelete = canDelete,
            onEdit = onEdit,
            onDelete = onDelete,
            modifier = Modifier.navigationBarsPadding(),
        )
    }
}

/**
 * The sheet's content: the title with the manager's trash and pencil, the kind badge, the
 * description when there is one, and the date and "Berlaku untuk" card. A Kegiatan has no target,
 * so its card holds the date alone.
 */
@Composable
internal fun EntryDetailContent(
    entry: CalendarEntry,
    canEdit: Boolean,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = Spacing.md, end = Spacing.md, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.title,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimaryLight,
                )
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
            KindBadge(entry.kind)
        }
        entry.description?.let {
            Text(text = it, modifier = Modifier.fillMaxWidth(), style = CustomTypography.rowBody, color = TextSecondaryLight)
        }
        CalendarCard {
            ValueRow(label = stringResource(R.string.calendar_detail_date), value = detailDate(entry))
            entry.targetText()?.let { target ->
                InsetDivider()
                ValueRow(label = stringResource(R.string.calendar_detail_applies_to), value = target)
            }
        }
    }
}

/** "Jumat, 25 Desember 2026" for one day, the range otherwise. */
private fun detailDate(entry: CalendarEntry): String =
    if (entry.isSingleDay) CalendarFormat.dayWithWeekday(entry.startDate) else CalendarFormat.range(entry.startDate, entry.endDate)

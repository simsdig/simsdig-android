package com.android.feature.calendar.ui.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Elevation
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.calendar.R
import com.android.feature.calendar.ui.components.CalendarCard
import com.android.feature.calendar.ui.components.CalendarTopBar
import com.android.feature.calendar.ui.components.DeleteConfirmDialog
import com.android.feature.calendar.ui.components.EntryDetailSheet
import com.android.feature.calendar.ui.components.EntryRow
import com.android.feature.calendar.ui.components.InsetDivider
import com.android.feature.calendar.ui.components.MonthCalendarCard
import com.android.feature.calendar.ui.components.SectionHeader
import com.android.feature.calendar.ui.components.TextAction
import com.android.feature.calendar.ui.util.CalendarFormat
import java.time.LocalDate

/**
 * Figma `Calendar / Android` (`Default`, `Date selected`, `Detail`, `Delete confirm`) and its
 * `View only` twin: the same screen, with the FAB, pencil and trash only for a manager.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarContent(
    uiState: CalendarUiState,
    onBack: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToday: () -> Unit,
    onRefresh: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onCloseEntry: () -> Unit,
    onAddEntry: () -> Unit,
    onEditEntry: () -> Unit,
    onDeleteEntry: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            CalendarTopBar(
                title = stringResource(R.string.calendar_title),
                navigationIcon = R.drawable.ic_ph_arrow_left,
                navigationLabel = stringResource(R.string.calendar_back),
                onNavigate = onBack,
            )
        },
        floatingActionButton = {
            if (uiState.canManage) AddFab(onClick = onAddEntry)
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = Spacing.md, end = Spacing.md, top = Spacing.xs, bottom = FAB_CLEARANCE),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                MonthCalendarCard(
                    month = uiState.month,
                    today = uiState.today,
                    selectedDate = uiState.selectedDate,
                    kindsByDate = uiState.kindsByDate,
                    onDateClick = onSelectDate,
                    onToday = onToday,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                )
                SelectedDateSection(uiState = uiState, onOpenEntry = onOpenEntry, onRetry = onRefresh)
            }
        }
    }

    uiState.openEntry?.let { entry ->
        EntryDetailSheet(
            entry = entry,
            canEdit = uiState.canManage,
            canDelete = uiState.canDelete(entry),
            onEdit = onEditEntry,
            onDelete = onDeleteEntry,
            onDismiss = onCloseEntry,
        )
    }

    uiState.deletion?.let { deletion ->
        DeleteConfirmDialog(
            entry = deletion.entry,
            impact = deletion.impact,
            onCancel = onCancelDelete,
            onConfirm = onConfirmDelete,
        )
    }
}

/** Figma "Section / Selected date": the date as a section header over its entries. */
@Composable
private fun SelectedDateSection(uiState: CalendarUiState, onOpenEntry: (String) -> Unit, onRetry: () -> Unit) {
    Column {
        val date = CalendarFormat.dayWithWeekday(uiState.selectedDate)
        SectionHeader(
            text = if (uiState.isSelectedToday) stringResource(R.string.calendar_selected_date_today, date) else date,
        )
        CalendarCard {
            when {
                uiState.isLoading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = LIST_PLACEHOLDER_HEIGHT),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Primary)
                }

                uiState.showError -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Spacing.md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    ListNote(uiState.error ?: stringResource(R.string.calendar_load_failed))
                    TextAction(label = stringResource(R.string.calendar_retry), onClick = onRetry)
                }

                uiState.selectedEntries.isEmpty() -> ListNote(
                    text = stringResource(R.string.calendar_date_empty),
                    modifier = Modifier.padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Spacing.md),
                )

                else -> uiState.selectedEntries.forEachIndexed { index, entry ->
                    if (index > 0) InsetDivider()
                    EntryRow(entry = entry, onClick = { onOpenEntry(entry.id) })
                }
            }
        }
    }
}

@Composable
private fun ListNote(text: String, modifier: Modifier = Modifier) {
    Text(text = text, modifier = modifier.fillMaxWidth(), style = CustomTypography.rowBody, color = TextSecondaryLight)
}

/** Figma "FAB / Add": 56dp, radius 16, primaryContainer with a brand plus and the md shadow. */
@Composable
private fun AddFab(onClick: () -> Unit) {
    FloatingActionButton(
        onClick = onClick,
        shape = RoundedCornerShape(BorderRadius.lg),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = Primary,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = Elevation.md),
    ) {
        Icon(painter = painterResource(R.drawable.ic_ph_plus), contentDescription = stringResource(R.string.calendar_add))
    }
}

/** Room under the last row so the FAB never covers it. */
private val FAB_CLEARANCE = 88.dp
private val LIST_PLACEHOLDER_HEIGHT = 120.dp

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
import androidx.compose.ui.text.style.TextAlign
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
import com.android.feature.calendar.ui.components.DateDialog
import com.android.feature.calendar.ui.components.DeleteConfirmDialog
import com.android.feature.calendar.ui.components.MonthCalendarCard
import com.android.feature.calendar.ui.components.TextAction
import java.time.LocalDate

/**
 * Figma `Calendar / Android` and its `View only` twin: the month, and the date modal a tap on a
 * date with entries opens. The FAB, and the pencil and trash in the modal, are a manager's only.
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
    onCloseDialog: () -> Unit,
    onAddEntry: () -> Unit,
    onEditEntry: (String) -> Unit,
    onDeleteEntry: (String) -> Unit,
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
                    selectedDate = uiState.selectionOnGrid,
                    kindsByDate = uiState.kindsByDate,
                    onDateClick = onSelectDate,
                    onToday = onToday,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                )
                LoadState(uiState = uiState, onRetry = onRefresh)
            }
        }
    }

    // The delete question replaces the date modal while it is asked; Batal brings the modal back.
    val deletion = uiState.deletion
    val dialogDate = uiState.dialogDate
    when {
        deletion != null -> DeleteConfirmDialog(
            entry = deletion.entry,
            impact = deletion.impact,
            isDeleting = uiState.isDeleting,
            onCancel = onCancelDelete,
            onConfirm = onConfirmDelete,
        )
        dialogDate != null -> DateDialog(
            date = dialogDate,
            entries = uiState.dialogEntries,
            canEdit = uiState::canEdit,
            canDelete = uiState::canDelete,
            onEdit = onEditEntry,
            onDelete = onDeleteEntry,
            onDismiss = onCloseDialog,
        )
    }
}

/**
 * The month's own status, under it: a spinner while the first read is out, and the failure with a
 * retry when there is nothing to show. A month that loaded needs nothing here.
 */
@Composable
private fun LoadState(uiState: CalendarUiState, onRetry: () -> Unit) {
    when {
        uiState.isLoading -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = LOAD_STATE_HEIGHT),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = Primary)
        }

        uiState.showError -> CalendarCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Spacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    text = uiState.error ?: stringResource(R.string.calendar_load_failed),
                    modifier = Modifier.fillMaxWidth(),
                    style = CustomTypography.rowBody,
                    color = TextSecondaryLight,
                    textAlign = TextAlign.Center,
                )
                TextAction(label = stringResource(R.string.calendar_retry), onClick = onRetry)
            }
        }
    }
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

/** Room under the month so the FAB never covers it. */
private val FAB_CLEARANCE = 88.dp
private val LOAD_STATE_HEIGHT = 120.dp

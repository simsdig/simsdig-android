package com.android.feature.calendar.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.Spacing
import com.android.feature.calendar.domain.model.CalendarImpact
import com.android.feature.calendar.ui.calendar.CalendarContent
import com.android.feature.calendar.ui.calendar.CalendarUiState
import com.android.feature.calendar.ui.components.DeleteConfirmCard
import com.android.feature.calendar.ui.components.EntryDetailContent
import com.android.feature.calendar.ui.components.SaveConfirmCard
import com.android.feature.calendar.ui.components.SheetDragHandle
import com.android.feature.calendar.ui.form.EntryFormContent
import com.android.feature.calendar.ui.form.EntryFormUiState

/*
 * One preview per Figma frame of `Calendar / Android` and `Calendar / Android / View only`, plus the
 * states the design leaves to the code, each in light and dark. Sheets and dialogs live in windows of
 * their own, which a preview does not draw, so they are laid over the screen in place: the same
 * content composables, over the same 32 % scrim.
 */

@Preview(name = "Light", widthDp = 412, heightDp = 915, showBackground = true)
@Preview(
    name = "Dark",
    widthDp = 412,
    heightDp = 915,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
internal annotation class StatePreviews

/** The app's theme over the body colour the root paints, as the running app has it. */
@Composable
private fun PreviewFrame(content: @Composable BoxScope.() -> Unit) {
    CoreAppTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundBodySolid),
            content = content,
        )
    }
}

@Composable
private fun CalendarPreview(state: CalendarUiState, overlay: (@Composable BoxScope.() -> Unit)? = null) {
    PreviewFrame {
        // The sheet and the dialog are drawn by the overlay, not by their windows.
        CalendarContent(
            uiState = state.copy(openEntry = null, deletion = null),
            onBack = {},
            onSelectDate = {},
            onPreviousMonth = {},
            onNextMonth = {},
            onToday = {},
            onRefresh = {},
            onOpenEntry = {},
            onCloseEntry = {},
            onAddEntry = {},
            onEditEntry = {},
            onDeleteEntry = {},
            onCancelDelete = {},
            onConfirmDelete = {},
        )
        overlay?.let { Scrim(it) }
    }
}

@Composable
private fun FormPreview(state: EntryFormUiState, confirmation: CalendarImpact? = null) {
    PreviewFrame {
        EntryFormContent(
            uiState = state,
            onClose = {},
            onSave = {},
            onKindChange = {},
            onTitleChange = {},
            onDescriptionChange = {},
            onStartDateChange = {},
            onEndDateChange = {},
            onAllGroupsChange = {},
            onGroupChange = { _, _ -> },
            onRetryLoad = {},
            onRetryGroups = {},
            onConfirmSave = {},
            onCancelConfirmation = {},
        )
        confirmation?.let { impact ->
            Scrim {
                SaveConfirmCard(
                    impact = impact,
                    onCancel = {},
                    onConfirm = {},
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = Spacing.xxxxl),
                )
            }
        }
    }
}

@Composable
private fun Scrim(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
        content = content,
    )
}

/** The detail sheet drawn in place: top radius 32, the drag handle, then the content. */
@Composable
private fun BoxScope.DetailSheet(state: CalendarUiState) {
    val entry = state.openEntry ?: return
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = BorderRadius.xxl, topEnd = BorderRadius.xxl))
            .background(BackgroundBodySolid),
    ) {
        SheetDragHandle()
        EntryDetailContent(
            entry = entry,
            canEdit = state.canManage,
            canDelete = state.canDelete(entry),
            onEdit = {},
            onDelete = {},
        )
    }
}

// ---- Calendar / Android ------------------------------------------------------------------------

@StatePreviews @Composable
private fun DefaultPreview() = CalendarPreview(CalendarPreviewData.default)

@StatePreviews @Composable
private fun DateSelectedPreview() = CalendarPreview(CalendarPreviewData.dateSelected)

@StatePreviews @Composable
private fun DetailPreview() = CalendarPreview(CalendarPreviewData.detail) { DetailSheet(CalendarPreviewData.detail) }

@StatePreviews @Composable
private fun FormPreview() = FormPreview(CalendarPreviewData.form)

@StatePreviews @Composable
private fun EditPreview() = FormPreview(CalendarPreviewData.edit)

@StatePreviews @Composable
private fun ConfirmPreview() = FormPreview(CalendarPreviewData.form, confirmation = CalendarPreviewData.heldToday)

@StatePreviews @Composable
private fun DeleteConfirmPreview() {
    val state = CalendarPreviewData.deleteConfirm
    CalendarPreview(state) {
        DetailSheet(state)
        Scrim {
            DeleteConfirmCard(
                entry = CalendarPreviewData.christmas,
                impact = null,
                onCancel = {},
                onConfirm = {},
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = Spacing.xxxxl),
            )
        }
    }
}

// ---- Calendar / Android / View only ------------------------------------------------------------

@StatePreviews @Composable
private fun ViewDefaultPreview() = CalendarPreview(CalendarPreviewData.viewDefault)

@StatePreviews @Composable
private fun ViewDateSelectedPreview() = CalendarPreview(CalendarPreviewData.viewDateSelected)

@StatePreviews @Composable
private fun ViewDetailPreview() =
    CalendarPreview(CalendarPreviewData.viewDetail) { DetailSheet(CalendarPreviewData.viewDetail) }

// ---- States the design leaves to the code ------------------------------------------------------

@StatePreviews @Composable
private fun LoadingPreview() = CalendarPreview(CalendarPreviewData.loading)

@StatePreviews @Composable
private fun FailedPreview() = CalendarPreview(CalendarPreviewData.failed)

@StatePreviews @Composable
private fun EmptyDatePreview() = CalendarPreview(CalendarPreviewData.emptyDate)

@StatePreviews @Composable
private fun FormEventPreview() = FormPreview(CalendarPreviewData.formEvent)

@StatePreviews @Composable
private fun FormMissingPreview() = FormPreview(CalendarPreviewData.formMissing)

@StatePreviews @Composable
private fun EditStartedPreview() = FormPreview(CalendarPreviewData.editStarted)

@StatePreviews @Composable
private fun ConfirmReleasedPreview() = FormPreview(CalendarPreviewData.edit, confirmation = CalendarPreviewData.released)

@StatePreviews @Composable
private fun DeleteReleasedPreview() {
    val state = CalendarPreviewData.detail.copy(openEntry = CalendarPreviewData.semesterBreak)
    CalendarPreview(state) {
        Scrim {
            DeleteConfirmCard(
                entry = CalendarPreviewData.semesterBreak,
                impact = CalendarPreviewData.released,
                onCancel = {},
                onConfirm = {},
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = Spacing.xxxxl),
            )
        }
    }
}

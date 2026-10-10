package com.android.feature.calendar.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.Spacing
import com.android.feature.calendar.ui.calendar.CalendarContent
import com.android.feature.calendar.ui.calendar.CalendarUiState
import com.android.feature.calendar.ui.calendar.PendingDeletion
import com.android.feature.calendar.ui.components.DateDialogCard
import com.android.feature.calendar.ui.components.DeleteConfirmCard
import com.android.feature.calendar.ui.components.SaveConfirmCard
import com.android.feature.calendar.ui.form.EntryFormContent
import com.android.feature.calendar.ui.form.EntryFormUiState

/*
 * One preview per Figma frame of `Calendar / Android` and `Calendar / Android / View only`, plus the
 * states the design leaves to the code, each in light and dark. Dialogs live in windows of their
 * own, which a preview does not draw, so they are laid over the screen in place: the same card
 * composables, over the same 32 % scrim.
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

/** The screen with its date modal or delete question drawn in place, as the state asks. */
@Composable
private fun CalendarPreview(state: CalendarUiState) {
    PreviewFrame {
        CalendarContent(
            uiState = state.copy(dialogDate = null, deletion = null),
            onBack = {},
            onSelectDate = {},
            onPreviousMonth = {},
            onNextMonth = {},
            onToday = {},
            onRefresh = {},
            onCloseDialog = {},
            onAddEntry = {},
            onEditEntry = {},
            onDeleteEntry = {},
            onCancelDelete = {},
            onConfirmDelete = {},
        )
        val deletion = state.deletion
        val dialogDate = state.dialogDate
        when {
            deletion != null -> Scrim {
                DeleteConfirmCard(
                    entry = deletion.entry,
                    impact = deletion.impact,
                    isDeleting = state.isDeleting,
                    onCancel = {},
                    onConfirm = {},
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = Spacing.xxxxl),
                )
            }
            dialogDate != null -> Scrim {
                DateDialogCard(
                    date = dialogDate,
                    entries = state.dialogEntries,
                    canEdit = state::canEdit,
                    canDelete = state::canDelete,
                    onEdit = {},
                    onDelete = {},
                    onClose = {},
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = Spacing.xl),
                )
            }
        }
    }
}

@Composable
private fun FormPreview(state: EntryFormUiState) {
    PreviewFrame {
        EntryFormContent(
            uiState = state.copy(confirmation = null),
            onClose = {},
            onSave = {},
            onKindChange = {},
            onTitleChange = {},
            onStartDateChange = {},
            onEndDateChange = {},
            onAllGroupsChange = {},
            onGroupChange = { _, _ -> },
            onRetryLoad = {},
            onRetryGroups = {},
            onConfirmSave = {},
            onCancelConfirmation = {},
        )
        state.confirmation?.let { pending ->
            Scrim {
                SaveConfirmCard(
                    impact = pending.impact,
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

// ---- Calendar / Android ------------------------------------------------------------------------

@StatePreviews @Composable
private fun DefaultPreview() = CalendarPreview(CalendarPreviewData.default)

@StatePreviews @Composable
private fun DateDialogPreview() = CalendarPreview(CalendarPreviewData.dateDialog)

@StatePreviews @Composable
private fun DateDialogStartedPreview() = CalendarPreview(CalendarPreviewData.dateDialogStarted)

@StatePreviews @Composable
private fun FormPreview() = FormPreview(CalendarPreviewData.form)

@StatePreviews @Composable
private fun EditPreview() = FormPreview(CalendarPreviewData.edit)

@StatePreviews @Composable
private fun ConfirmPreview() = FormPreview(CalendarPreviewData.confirming(CalendarPreviewData.heldToday))

@StatePreviews @Composable
private fun DeleteConfirmPreview() = CalendarPreview(CalendarPreviewData.deleteConfirm)

// ---- Calendar / Android / View only ------------------------------------------------------------

@StatePreviews @Composable
private fun ViewDefaultPreview() = CalendarPreview(CalendarPreviewData.viewDefault)

@StatePreviews @Composable
private fun ViewDateDialogPreview() = CalendarPreview(CalendarPreviewData.viewDateDialog)

@StatePreviews @Composable
private fun ViewDateDialogStartedPreview() = CalendarPreview(CalendarPreviewData.viewDateDialogStarted)

// ---- States the design leaves to the code ------------------------------------------------------

@StatePreviews @Composable
private fun LoadingPreview() = CalendarPreview(CalendarPreviewData.loading)

@StatePreviews @Composable
private fun FailedPreview() = CalendarPreview(CalendarPreviewData.failed)

@StatePreviews @Composable
private fun DeleteEventPreview() = CalendarPreview(CalendarPreviewData.deleteEvent)

@StatePreviews @Composable
private fun DeletingPreview() = CalendarPreview(CalendarPreviewData.deleteConfirm.copy(isDeleting = true))

@StatePreviews @Composable
private fun FormEventPreview() = FormPreview(CalendarPreviewData.formEvent)

@StatePreviews @Composable
private fun FormMissingPreview() = FormPreview(CalendarPreviewData.formMissing)

@StatePreviews @Composable
private fun FormSavingPreview() = FormPreview(CalendarPreviewData.formSaving)

@StatePreviews @Composable
private fun FormGroupsFailedPreview() = FormPreview(CalendarPreviewData.formGroupsFailed)

@StatePreviews @Composable
private fun FormLoadingEntryPreview() = FormPreview(CalendarPreviewData.formLoadingEntry)

@StatePreviews @Composable
private fun FormLoadFailedPreview() = FormPreview(CalendarPreviewData.formLoadFailed)

@StatePreviews @Composable
private fun EditStartedPreview() = FormPreview(CalendarPreviewData.editStarted)

@StatePreviews @Composable
private fun ConfirmPastPreview() = FormPreview(CalendarPreviewData.confirming(CalendarPreviewData.heldPast))

@StatePreviews @Composable
private fun ConfirmReleasedPreview() = FormPreview(CalendarPreviewData.confirming(CalendarPreviewData.released))

@StatePreviews @Composable
private fun DeleteReleasedPreview() = CalendarPreview(
    CalendarPreviewData.default.copy(
        deletion = PendingDeletion(
            CalendarPreviewData.semesterBreak,
            CalendarPreviewData.released,
        ),
    ),
)

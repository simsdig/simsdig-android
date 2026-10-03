package com.android.feature.calendar.ui.form

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.DatePickerField
import com.android.core.designsystem.components.TextInputField
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.InputBorderLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Primary16
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.calendar.R
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.TargetGroup
import com.android.feature.calendar.ui.components.CalendarTopBar
import com.android.feature.calendar.ui.components.SaveConfirmDialog
import com.android.feature.calendar.ui.components.TextAction
import com.android.feature.calendar.ui.components.labelRes
import com.android.feature.calendar.ui.util.CalendarFormat
import java.time.LocalDate

/**
 * Figma `Form` and `Edit`: a full screen on bg/surface with a close button and "Simpan" in the top
 * bar, then the kind, the title, the dates, the description and, for a Libur, "Berlaku untuk".
 * The `Confirm` dialog rides on top when the save needs the manager's yes.
 */
@Composable
fun EntryFormContent(
    uiState: EntryFormUiState,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onKindChange: (EntryKind) -> Unit,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onStartDateChange: (LocalDate) -> Unit,
    onEndDateChange: (LocalDate) -> Unit,
    onAllGroupsChange: (Boolean) -> Unit,
    onGroupChange: (String, Boolean) -> Unit,
    onRetryLoad: () -> Unit,
    onRetryGroups: () -> Unit,
    onConfirmSave: () -> Unit,
    onCancelConfirmation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundPaperLight),
    ) {
        CalendarTopBar(
            title = stringResource(formTitle(uiState)),
            navigationIcon = R.drawable.ic_ph_x,
            navigationLabel = stringResource(R.string.calendar_form_close),
            onNavigate = onClose,
        ) {
            if (uiState.isSaving) {
                Box(modifier = Modifier.size(SAVE_SLOT_SIZE), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(PROGRESS_SIZE), color = Primary, strokeWidth = 2.dp)
                }
            } else {
                TextAction(label = stringResource(R.string.calendar_save), onClick = onSave, enabled = uiState.isReady)
            }
        }
        when {
            uiState.isLoadingEntry -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Primary)
            }
            uiState.loadError != null -> LoadFailed(message = uiState.loadError, onRetry = onRetryLoad)
            else -> FormFields(
                uiState = uiState,
                onKindChange = onKindChange,
                onTitleChange = onTitleChange,
                onDescriptionChange = onDescriptionChange,
                onStartDateChange = onStartDateChange,
                onEndDateChange = onEndDateChange,
                onAllGroupsChange = onAllGroupsChange,
                onGroupChange = onGroupChange,
                onRetryGroups = onRetryGroups,
            )
        }
    }

    uiState.confirmation?.let { impact ->
        SaveConfirmDialog(impact = impact, onCancel = onCancelConfirmation, onConfirm = onConfirmSave)
    }
}

@Composable
private fun FormFields(
    uiState: EntryFormUiState,
    onKindChange: (EntryKind) -> Unit,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onStartDateChange: (LocalDate) -> Unit,
    onEndDateChange: (LocalDate) -> Unit,
    onAllGroupsChange: (Boolean) -> Unit,
    onGroupChange: (String, Boolean) -> Unit,
    onRetryGroups: () -> Unit,
) {
    val locked = uiState.isLocked
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(start = Spacing.md, end = Spacing.md, top = Spacing.xs, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        if (locked) {
            Text(
                text = stringResource(R.string.calendar_form_started_hint),
                style = CustomTypography.rowBody,
                color = TextSecondaryLight,
            )
        }
        KindSelector(selected = uiState.kind, enabled = !locked, onSelect = onKindChange)
        TextInputField(
            value = uiState.title,
            onValueChange = onTitleChange,
            label = stringResource(R.string.calendar_form_title_label),
            isError = uiState.showTitleError,
            errorMessage = stringResource(R.string.calendar_form_title_required).takeIf { uiState.showTitleError },
        )
        DateField(
            label = stringResource(R.string.calendar_form_start_label),
            date = uiState.startDate,
            enabled = !locked,
            onDateChange = onStartDateChange,
        )
        DateField(
            label = stringResource(R.string.calendar_form_end_label),
            date = uiState.endDate,
            enabled = !locked,
            minDate = uiState.startDate,
            onDateChange = onEndDateChange,
        )
        TextInputField(
            value = uiState.description,
            onValueChange = onDescriptionChange,
            label = stringResource(R.string.calendar_form_description_label),
            singleLine = false,
            minLines = DESCRIPTION_MIN_LINES,
        )
        if (uiState.showTarget) {
            TargetSection(
                uiState = uiState,
                enabled = !locked,
                onAllGroupsChange = onAllGroupsChange,
                onGroupChange = onGroupChange,
                onRetryGroups = onRetryGroups,
            )
        }
    }
}

/** Figma "Segmented button / Jenis": Libur | Kegiatan, the chosen one tinted with a check. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KindSelector(selected: EntryKind, enabled: Boolean, onSelect: (EntryKind) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        EntryKind.entries.forEachIndexed { index, kind ->
            SegmentedButton(
                selected = kind == selected,
                onClick = { onSelect(kind) },
                enabled = enabled,
                shape = SegmentedButtonDefaults.itemShape(index = index, count = EntryKind.entries.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = Primary16,
                    activeContentColor = Primary,
                    activeBorderColor = InputBorderLight,
                    inactiveContainerColor = BackgroundPaperLight,
                    inactiveContentColor = TextPrimaryLight,
                    inactiveBorderColor = InputBorderLight,
                    disabledActiveContainerColor = Primary16,
                    disabledActiveContentColor = Primary,
                    disabledActiveBorderColor = InputBorderLight,
                ),
                icon = {
                    if (kind == selected) {
                        Icon(
                            painter = painterResource(R.drawable.ic_ph_check),
                            contentDescription = null,
                            modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                        )
                    }
                },
            ) {
                Text(text = stringResource(kind.labelRes), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/**
 * Figma "Date field": the shared [DatePickerField], showing "Rabu, 16 Desember 2026". A locked one
 * is a disabled field with the same look, since the picker field cannot be disabled.
 */
@Composable
private fun DateField(
    label: String,
    date: LocalDate,
    enabled: Boolean,
    onDateChange: (LocalDate) -> Unit,
    minDate: LocalDate? = null,
) {
    val shown = CalendarFormat.dayWithWeekday(date)
    if (enabled) {
        DatePickerField(
            label = label,
            value = shown,
            onDateSelected = { picked -> LocalDate.parse(picked).let(onDateChange) },
            initialDate = date.toString(),
            minDate = minDate?.toString(),
        )
    } else {
        TextInputField(
            value = shown,
            onValueChange = {},
            label = label,
            enabled = false,
            readOnly = true,
            trailingIcon = {
                Icon(painter = painterResource(R.drawable.ic_ph_calendar_blank), contentDescription = null)
            },
        )
    }
}

/** Figma "Chip group / Berlaku untuk": Semua, then every targetable group, then the hint. */
@Composable
private fun TargetSection(
    uiState: EntryFormUiState,
    enabled: Boolean,
    onAllGroupsChange: (Boolean) -> Unit,
    onGroupChange: (String, Boolean) -> Unit,
    onRetryGroups: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(R.string.calendar_form_applies_label),
            style = CustomTypography.rowBody,
            color = TextSecondaryLight,
        )
        Column {
            CheckOption(
                label = stringResource(R.string.calendar_target_all),
                checked = uiState.allGroups,
                enabled = enabled,
                onCheckedChange = onAllGroupsChange,
            )
            uiState.groups.forEach { group: TargetGroup ->
                CheckOption(
                    label = group.name,
                    checked = !uiState.allGroups && group.id in uiState.groupIds,
                    enabled = enabled,
                    onCheckedChange = { onGroupChange(group.id, it) },
                )
            }
            when {
                uiState.isLoadingGroups -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = OPTION_HEIGHT),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(PROGRESS_SIZE), color = Primary, strokeWidth = 2.dp)
                }
                uiState.groupsError != null -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.calendar_form_groups_failed),
                        modifier = Modifier.weight(1f),
                        style = CustomTypography.rowBody,
                        color = TextSecondaryLight,
                    )
                    TextAction(label = stringResource(R.string.calendar_retry), onClick = onRetryGroups)
                }
            }
        }
        if (uiState.showTargetError) {
            Text(
                text = stringResource(R.string.calendar_form_target_required),
                style = CustomTypography.rowCaption,
                color = Error,
            )
        }
        Text(
            text = stringResource(R.string.calendar_form_applies_hint),
            style = CustomTypography.rowCaption,
            color = TextSecondaryLight,
        )
    }
}

/** One 48dp option: the Material 3 checkbox and its label, the whole row toggling it. */
@Composable
private fun CheckOption(label: String, checked: Boolean, enabled: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = OPTION_HEIGHT)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = Primary,
                uncheckedColor = TextSecondaryLight,
                checkmarkColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier.size(OPTION_HEIGHT),
        )
        Text(text = label, style = CustomTypography.rowBody, color = TextPrimaryLight)
    }
}

@Composable
private fun LoadFailed(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterVertically),
    ) {
        Text(
            text = message.ifBlank { stringResource(R.string.calendar_form_load_failed) },
            style = CustomTypography.rowBody,
            color = TextSecondaryLight,
        )
        TextAction(label = stringResource(R.string.calendar_retry), onClick = onRetry)
    }
}

private fun formTitle(uiState: EntryFormUiState): Int = when {
    !uiState.isEdit -> R.string.calendar_form_add_title
    (uiState.original?.kind ?: uiState.kind) == EntryKind.EVENT -> R.string.calendar_form_edit_event_title
    else -> R.string.calendar_form_edit_holiday_title
}

private const val DESCRIPTION_MIN_LINES = 5
private val OPTION_HEIGHT = 48.dp
private val PROGRESS_SIZE = 24.dp
private val SAVE_SLOT_SIZE = 48.dp

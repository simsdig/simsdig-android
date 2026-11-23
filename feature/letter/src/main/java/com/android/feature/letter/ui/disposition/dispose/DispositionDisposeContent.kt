package com.android.feature.letter.ui.disposition.dispose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.model.disposition.Nature
import com.android.feature.letter.ui.components.ButtonCustom
import com.android.feature.letter.ui.components.DatePickerField
import com.android.feature.letter.ui.components.DropdownField
import com.android.feature.letter.ui.components.DropdownOption
import com.android.feature.letter.ui.components.LoadingOverlay
import com.android.feature.letter.ui.components.TextInputField
import com.android.feature.letter.ui.disposition.components.DispositionErrorState
import com.android.feature.letter.ui.disposition.components.DispositionTopBar
import com.android.feature.letter.ui.disposition.components.PickerField
import com.android.feature.letter.ui.disposition.components.RecipientPickerSheet
import com.android.feature.letter.ui.disposition.components.RecipientPickerState
import com.android.feature.letter.ui.disposition.components.SelectedRecipient

val INSTRUCTION_OPTIONS: List<DropdownOption<Instruction>> =
    Instruction.entries.filter { it != Instruction.UNKNOWN }.map { DropdownOption(it, it.label) }

class DispositionDisposeActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onNatureChange: (Nature) -> Unit = {},
    val onOpenPicker: () -> Unit = {},
    val onPickerQuery: (String) -> Unit = {},
    val onPickerRetry: () -> Unit = {},
    val onPickerDismiss: () -> Unit = {},
    val onRecipientSelected: (SelectedRecipient) -> Unit = {},
    val onInstructionChange: (Instruction) -> Unit = {},
    val onNoteChange: (String) -> Unit = {},
    val onDeadlineChange: (String) -> Unit = {},
    val onSubmit: () -> Unit = {},
)

@Composable
fun DispositionDisposeContent(
    uiState: DispositionDisposeUiState,
    picker: RecipientPickerState,
    actions: DispositionDisposeActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        topBar = { DispositionTopBar(title = "Disposisi", onBack = actions.onBack) },
        containerColor = BackgroundDefaultLight,
        modifier = modifier,
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                uiState.loadError != null ->
                    DispositionErrorState(uiState.loadError, actions.onRetry, Modifier.align(Alignment.Center))
                else -> Form(uiState, actions)
            }
            LoadingOverlay(isLoading = uiState.isSubmitting, message = "Mengirim...")
        }
    }

    RecipientPickerSheet(
        state = picker,
        onQueryChange = actions.onPickerQuery,
        onRetry = actions.onPickerRetry,
        onDismiss = actions.onPickerDismiss,
        onSelect = actions.onRecipientSelected,
    )
}

@Composable
private fun Form(uiState: DispositionDisposeUiState, actions: DispositionDisposeActions) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Dimens.CONTENT_VERTICAL_PADDING),
        verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING),
    ) {
        uiState.letter?.let { letter ->
            TextInputField(
                value = letter.subject,
                onValueChange = {},
                label = "Perihal surat",
                readOnly = true,
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        DropdownField(
            label = "Sifat",
            selectedValue = uiState.nature,
            options = SELECTABLE_NATURES.map { DropdownOption(it, it.label) },
            onValueSelected = actions.onNatureChange,
        )

        PickerField(
            label = "Penerima",
            value = uiState.recipient?.label.orEmpty(),
            placeholder = "Pilih penerima",
            onClick = actions.onOpenPicker,
            errorMessage = uiState.errors[DisposeField.RECIPIENT],
        )

        DropdownField(
            label = "Instruksi",
            selectedValue = uiState.instruction,
            options = INSTRUCTION_OPTIONS,
            onValueSelected = actions.onInstructionChange,
            placeholder = "Pilih instruksi",
            isError = uiState.errors.containsKey(DisposeField.INSTRUCTION),
            errorMessage = uiState.errors[DisposeField.INSTRUCTION],
        )

        TextInputField(
            value = uiState.note,
            onValueChange = actions.onNoteChange,
            label = "Catatan (opsional)",
            singleLine = false,
            minLines = 3,
            maxLines = 6,
            helperText = "${uiState.note.length}/$DISPOSITION_NOTE_MAX",
            isError = uiState.errors.containsKey(DisposeField.NOTE),
            errorMessage = uiState.errors[DisposeField.NOTE],
            modifier = Modifier.fillMaxWidth(),
        )

        DatePickerField(
            label = "Batas waktu",
            value = uiState.deadline,
            onDateSelected = actions.onDeadlineChange,
            isError = uiState.errors.containsKey(DisposeField.DEADLINE),
            errorMessage = uiState.errors[DisposeField.DEADLINE],
            initialDate = uiState.deadline.ifBlank { null },
        )

        ButtonCustom(
            text = "Kirim Disposisi",
            onClick = actions.onSubmit,
            enabled = uiState.canSubmit,
            isFullWidth = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

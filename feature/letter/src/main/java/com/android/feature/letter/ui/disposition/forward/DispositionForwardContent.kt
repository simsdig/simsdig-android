package com.android.feature.letter.ui.disposition.forward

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.ui.components.ButtonCustom
import com.android.feature.letter.ui.components.DropdownField
import com.android.feature.letter.ui.components.LoadingOverlay
import com.android.feature.letter.ui.components.TextInputField
import com.android.feature.letter.ui.disposition.DispositionFormat
import com.android.feature.letter.ui.disposition.components.DispositionErrorState
import com.android.feature.letter.ui.disposition.components.DispositionTopBar
import com.android.feature.letter.ui.disposition.components.PickerField
import com.android.feature.letter.ui.disposition.components.RecipientPickerSheet
import com.android.feature.letter.ui.disposition.components.RecipientPickerState
import com.android.feature.letter.ui.disposition.components.SelectedRecipient
import com.android.feature.letter.ui.disposition.dispose.INSTRUCTION_OPTIONS

class DispositionForwardActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpenPicker: () -> Unit = {},
    val onPickerQuery: (String) -> Unit = {},
    val onPickerRetry: () -> Unit = {},
    val onPickerDismiss: () -> Unit = {},
    val onRecipientSelected: (SelectedRecipient) -> Unit = {},
    val onInstructionChange: (Instruction) -> Unit = {},
    val onNoteChange: (String) -> Unit = {},
    val onSubmit: () -> Unit = {},
)

@Composable
fun DispositionForwardContent(
    uiState: DispositionForwardUiState,
    picker: RecipientPickerState,
    actions: DispositionForwardActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        topBar = { DispositionTopBar(title = "Teruskan Disposisi", onBack = actions.onBack) },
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
private fun Form(uiState: DispositionForwardUiState, actions: DispositionForwardActions) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Dimens.CONTENT_VERTICAL_PADDING),
        verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING),
    ) {
        if (uiState.subject.isNotBlank()) {
            TextInputField(
                value = uiState.subject,
                onValueChange = {},
                label = "Perihal surat",
                readOnly = true,
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Column {
            TextInputField(
                value = DispositionFormat.day(uiState.deadline),
                onValueChange = {},
                label = "Batas waktu",
                readOnly = true,
                enabled = false,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Batas waktu dari kepala sekolah tidak bisa diubah",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
            )
        }

        PickerField(
            label = "Penerima",
            value = uiState.recipient?.label.orEmpty(),
            placeholder = "Pilih penerima",
            onClick = actions.onOpenPicker,
            errorMessage = uiState.errors[ForwardField.RECIPIENT],
        )

        DropdownField(
            label = "Instruksi",
            selectedValue = uiState.instruction,
            options = INSTRUCTION_OPTIONS,
            onValueSelected = actions.onInstructionChange,
            placeholder = "Pilih instruksi",
            isError = uiState.errors.containsKey(ForwardField.INSTRUCTION),
            errorMessage = uiState.errors[ForwardField.INSTRUCTION],
        )

        TextInputField(
            value = uiState.note,
            onValueChange = actions.onNoteChange,
            label = "Catatan (opsional)",
            singleLine = false,
            minLines = 3,
            maxLines = 6,
            helperText = "${uiState.note.length}/$FORWARD_NOTE_MAX",
            isError = uiState.errors.containsKey(ForwardField.NOTE),
            errorMessage = uiState.errors[ForwardField.NOTE],
            modifier = Modifier.fillMaxWidth(),
        )

        ButtonCustom(
            text = "Teruskan",
            onClick = actions.onSubmit,
            enabled = uiState.canSubmit,
            isFullWidth = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

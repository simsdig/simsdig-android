package com.android.feature.letter.ui.disposition.close

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.feature.letter.R
import com.android.feature.letter.domain.model.disposition.Decision
import com.android.feature.letter.domain.model.disposition.DispositionResult
import com.android.feature.letter.domain.model.disposition.Person
import com.android.feature.letter.ui.components.ButtonCustom
import com.android.feature.letter.ui.components.LoadingOverlay
import com.android.feature.letter.ui.components.TextInputField
import com.android.feature.letter.ui.disposition.components.DispositionErrorState
import com.android.feature.letter.ui.disposition.components.DispositionTopBar
import com.android.feature.letter.ui.disposition.components.FieldError
import com.android.feature.letter.ui.disposition.components.FieldLabel
import com.android.feature.letter.ui.disposition.components.PeoplePickerSheet
import com.android.feature.letter.ui.disposition.components.RadioOptionGroup
import com.android.feature.letter.ui.disposition.components.RecipientPickerState

class DispositionCloseActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onResultChange: (DispositionResult) -> Unit = {},
    val onPointsChange: (String) -> Unit = {},
    val onNoteChange: (String) -> Unit = {},
    val onDecisionChange: (Decision) -> Unit = {},
    val onOpenAssignees: () -> Unit = {},
    val onAssigneeQuery: (String) -> Unit = {},
    val onAssigneeRetry: () -> Unit = {},
    val onAssigneeDismiss: () -> Unit = {},
    val onAssigneeToggle: (Person) -> Unit = {},
    val onAssigneeRemove: (Person) -> Unit = {},
    val onScan: () -> Unit = {},
    val onPickFile: () -> Unit = {},
    val onProofRemove: (Int) -> Unit = {},
    val onSubmit: () -> Unit = {},
)

@Composable
fun DispositionCloseContent(
    uiState: DispositionCloseUiState,
    assigneePicker: RecipientPickerState,
    actions: DispositionCloseActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        topBar = { DispositionTopBar(title = "Tutup Disposisi", onBack = actions.onBack) },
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

    PeoplePickerSheet(
        state = assigneePicker,
        selected = uiState.assignees,
        limit = MAX_ASSIGNEES,
        onQueryChange = actions.onAssigneeQuery,
        onRetry = actions.onAssigneeRetry,
        onToggle = actions.onAssigneeToggle,
        onDismiss = actions.onAssigneeDismiss,
    )
}

@Composable
private fun Form(uiState: DispositionCloseUiState, actions: DispositionCloseActions) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Dimens.CONTENT_VERTICAL_PADDING),
        verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING),
    ) {
        uiState.letter?.let {
            TextInputField(
                value = it.subject,
                onValueChange = {},
                label = "Perihal surat",
                readOnly = true,
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Column {
            FieldLabel("Hasil tindak lanjut")
            RadioOptionGroup(
                options = uiState.resultOptions.map { it to it.label },
                selected = uiState.result,
                onSelect = actions.onResultChange,
            )
        }

        if (uiState.takesPoints) {
            TextInputField(
                value = uiState.points,
                onValueChange = actions.onPointsChange,
                label = "Poin jawaban",
                singleLine = false,
                minLines = 4,
                maxLines = 8,
                helperText = "${uiState.points.length}/$POINTS_MAX",
                isError = uiState.errors.containsKey(CloseField.POINTS),
                errorMessage = uiState.errors[CloseField.POINTS],
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (uiState.takesAssignees) AssigneeSection(uiState, actions)

        if (uiState.needsDecision) {
            Column {
                FieldLabel("Keputusan")
                RadioOptionGroup(
                    options = uiState.decisionOptions,
                    selected = uiState.decision,
                    onSelect = actions.onDecisionChange,
                )
                FieldError(uiState.errors[CloseField.DECISION])
            }
        }

        when (uiState.result) {
            DispositionResult.EXECUTED -> {
                TextInputField(
                    value = uiState.note,
                    onValueChange = actions.onNoteChange,
                    label = "Catatan pelaksanaan",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 6,
                    helperText = "${uiState.note.length}/$CLOSE_NOTE_MAX",
                    isError = uiState.errors.containsKey(CloseField.NOTE),
                    errorMessage = uiState.errors[CloseField.NOTE],
                    modifier = Modifier.fillMaxWidth(),
                )
                ProofSection(uiState, actions)
            }
            DispositionResult.ARCHIVED -> TextInputField(
                value = uiState.note,
                onValueChange = actions.onNoteChange,
                label = "Catatan (opsional)",
                singleLine = false,
                minLines = 3,
                maxLines = 6,
                helperText = "${uiState.note.length}/$CLOSE_NOTE_MAX",
                isError = uiState.errors.containsKey(CloseField.NOTE),
                errorMessage = uiState.errors[CloseField.NOTE],
                modifier = Modifier.fillMaxWidth(),
            )
            else -> Unit
        }

        ButtonCustom(
            text = uiState.submitLabel,
            onClick = actions.onSubmit,
            enabled = uiState.canSubmit && !uiState.isUploading,
            isFullWidth = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssigneeSection(uiState: DispositionCloseUiState, actions: DispositionCloseActions) {
    Column {
        FieldLabel("Petugas yang ditugaskan")
        if (uiState.assignees.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                uiState.assignees.forEach { person ->
                    InputChip(
                        selected = false,
                        onClick = { actions.onAssigneeRemove(person) },
                        label = { Text(person.name) },
                        trailingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_close_24),
                                contentDescription = "Hapus ${person.name}",
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }
        }
        OutlinedButton(onClick = actions.onOpenAssignees) {
            Text(if (uiState.assignees.isEmpty()) "Pilih petugas" else "Ubah petugas")
        }
        FieldError(uiState.errors[CloseField.ASSIGNEES])
    }
}

@Composable
private fun ProofSection(uiState: DispositionCloseUiState, actions: DispositionCloseActions) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel("Bukti pelaksanaan (opsional)")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = actions.onScan,
                enabled = uiState.remainingProofSlots > 0,
                modifier = Modifier.weight(1f),
            ) { Text("Pindai dokumen") }
            OutlinedButton(
                onClick = actions.onPickFile,
                enabled = uiState.remainingProofSlots > 0,
                modifier = Modifier.weight(1f),
            ) { Text("Pilih berkas") }
        }
        Text(
            text = "${uiState.proofs.size} dari $MAX_PROOFS berkas. PDF, JPG, atau PNG; maksimal 2 MB per berkas.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        uiState.proofs.forEach { proof ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(proof.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    Text(
                        text = if (proof.status == ProofStatus.UPLOADING) "Mengunggah..." else "Terunggah",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (proof.status == ProofStatus.UPLOADING) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
                IconButton(onClick = { actions.onProofRemove(proof.id) }) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_close_24),
                        contentDescription = "Hapus ${proof.name}",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        FieldError(uiState.errors[CloseField.PROOFS])
    }
}

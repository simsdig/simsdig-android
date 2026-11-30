package com.android.feature.letter.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import com.android.core.designsystem.theme.BorderRadius
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.Dimens

/** The text the sheets show for a blank required note; the view models use the same one. */
const val NOTE_REQUIRED_MESSAGE = "Catatan wajib diisi"

/**
 * A bottom sheet that asks for one note before an action goes out. A required note blocks the
 * submit button while it is blank; [warning] is an error-tinted box for an action that cannot be
 * undone and [description] is the one-line helper under the title.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteActionSheet(
    title: String,
    confirmLabel: String,
    noteRequired: Boolean,
    maxLength: Int,
    isSubmitting: Boolean,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    warning: String? = null,
    destructive: Boolean = false,
    description: String? = null,
    confirmIcon: ImageVector = ApprovalCheckIcon,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var note by rememberSaveable { mutableStateOf("") }
    val blankRequired = noteRequired && note.isBlank()

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                description?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (warning != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.1f), RoundedCornerShape(BorderRadius.md))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = warning,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            TextInputField(
                value = note,
                onValueChange = { note = it.take(maxLength) },
                label = if (noteRequired) "Catatan" else "Catatan (opsional)",
                singleLine = false,
                minLines = 3,
                maxLines = 6,
                enabled = !isSubmitting,
                isError = blankRequired,
                errorMessage = if (blankRequired) NOTE_REQUIRED_MESSAGE else null,
                helperText = "${note.length}/$maxLength",
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                ApprovalButton(
                    action = ApprovalBarAction(
                        id = "cancel",
                        label = "Batal",
                        icon = ApprovalCloseIcon,
                        style = ApprovalButtonStyle.NEUTRAL,
                        onClick = onDismiss,
                    ),
                    enabled = !isSubmitting,
                    modifier = Modifier.weight(1f),
                )
                ApprovalButton(
                    action = ApprovalBarAction(
                        id = "confirm",
                        label = confirmLabel,
                        icon = confirmIcon,
                        style = if (destructive) ApprovalButtonStyle.ERROR_FILLED else ApprovalButtonStyle.PRIMARY,
                        onClick = { onSubmit(note) },
                    ),
                    enabled = !isSubmitting && !blankRequired,
                    loading = isSubmitting,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

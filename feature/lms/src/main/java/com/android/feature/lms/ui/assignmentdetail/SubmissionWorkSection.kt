package com.android.feature.lms.ui.assignmentdetail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.feature.lms.domain.model.SubmissionFileType
import com.android.feature.lms.domain.model.SubmissionStatus
import com.android.feature.lms.ui.components.HtmlText
import com.android.feature.lms.ui.components.LmsAttachmentList
import com.android.feature.lms.ui.components.LmsAttachmentStyle

/**
 * The student's own work on an assignment: a written answer, any number of file/link attachments,
 * and the turn-in itself.
 *
 * Everything is always visible — only the affordances change with status. While the draft is open the
 * answer is an editor and each attachment carries a remove button; once turned in the same content is
 * rendered read-only, with "Batalkan Pengumpulan" in place of "Kumpulkan" for as long as the server
 * would still accept a withdrawal.
 */
@Composable
fun SubmissionWorkSection(
    uiState: AssignmentDetailUiState,
    onAnswerChange: (String) -> Unit,
    onPickFile: () -> Unit,
    onAddLink: (String) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onSubmit: () -> Unit,
    onUnsubmit: () -> Unit,
) {
    var showAddSheet by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showUnsubmitConfirm by remember { mutableStateOf(false) }

    AnswerBlock(uiState = uiState, onAnswerChange = onAnswerChange)

    Spacer(Modifier.height(16.dp))
    AttachmentBlock(
        uiState = uiState,
        onAdd = { showAddSheet = true },
        onRemove = onRemoveAttachment,
    )

    Spacer(Modifier.height(16.dp))
    ActionBlock(
        uiState = uiState,
        onSubmit = onSubmit,
        onUnsubmit = { showUnsubmitConfirm = true },
    )

    if (showAddSheet) {
        AddAttachmentSheet(
            onDismiss = { showAddSheet = false },
            onPickFile = {
                showAddSheet = false
                onPickFile()
            },
            onPickLink = {
                showAddSheet = false
                showLinkDialog = true
            },
        )
    }

    if (showLinkDialog) {
        AddLinkDialog(
            onDismiss = { showLinkDialog = false },
            onConfirm = { url ->
                showLinkDialog = false
                onAddLink(url)
            },
        )
    }

    if (showUnsubmitConfirm) {
        UnsubmitConfirmDialog(
            onDismiss = { showUnsubmitConfirm = false },
            onConfirm = {
                showUnsubmitConfirm = false
                onUnsubmit()
            },
        )
    }
}

// ---- Answer ----

@Composable
private fun AnswerBlock(uiState: AssignmentDetailUiState, onAnswerChange: (String) -> Unit) {
    BlockLabel("Jawaban")
    Spacer(Modifier.height(8.dp))

    if (uiState.isEditable) {
        OutlinedTextField(
            value = uiState.answerDraft,
            onValueChange = onAnswerChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Tulis jawabanmu di sini…") },
            minLines = 4,
            maxLines = 12,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Primary,
                unfocusedBorderColor = DividerLight,
                cursorColor = Primary,
            ),
        )
        // Saved on a debounce rather than a button, so the state has to be visible somewhere.
        Text(
            text = if (uiState.isSavingAnswer) "Menyimpan…" else "Jawaban tersimpan otomatis",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondaryLight,
            modifier = Modifier.padding(top = 4.dp),
        )
    } else {
        val answer = uiState.assignment?.submission?.textContent
        if (answer.isNullOrBlank()) {
            Text(
                text = "Tidak ada jawaban teks.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            HtmlText(html = answer, modifier = Modifier.fillMaxWidth())
        }
    }
}

// ---- Attachments ----

@Composable
private fun AttachmentBlock(
    uiState: AssignmentDetailUiState,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BlockLabel("Lampiran", modifier = Modifier.weight(1f))
        if (uiState.isEditable) {
            Text(
                text = "${uiState.attachments.size}/${SubmissionFileType.MAX_ATTACHMENTS}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondaryLight,
            )
        }
    }
    Spacer(Modifier.height(8.dp))

    if (uiState.attachments.isEmpty() && !uiState.isEditable) {
        Text(
            text = "Tidak ada lampiran.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    if (uiState.attachments.isNotEmpty()) {
        LmsAttachmentList(
            attachments = uiState.attachments,
            style = LmsAttachmentStyle.Outlined,
            onRemove = if (uiState.isEditable) ({ onRemove(it.id) }) else null,
            removingIds = uiState.removingAttachmentIds,
        )
    }

    if (!uiState.isEditable) return

    Spacer(Modifier.height(10.dp))
    when {
        uiState.isUploadingAttachment -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Mengunggah lampiran…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        uiState.attachments.size >= SubmissionFileType.MAX_ATTACHMENTS -> Text(
            text = "Maksimal ${SubmissionFileType.MAX_ATTACHMENTS} lampiran.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondaryLight,
        )

        else -> OutlinedButton(
            onClick = onAdd,
            enabled = uiState.canAddAttachment,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Tambah Lampiran", fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddAttachmentSheet(
    onDismiss: () -> Unit,
    onPickFile: () -> Unit,
    onPickLink: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BackgroundBodySolid,
        sheetState = rememberModalBottomSheetState(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 4.dp),
        ) {
            Text(
                text = "Tambah Lampiran",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(14.dp))
            AttachmentOption(
                icon = Icons.Filled.Description,
                label = "Dokumen",
                sublabel = "${SubmissionFileType.LABEL} (maks. ${SubmissionFileType.MAX_SIZE_LABEL})",
                accent = Info,
                onClick = onPickFile,
            )
            Spacer(Modifier.height(10.dp))
            AttachmentOption(
                icon = Icons.Filled.Link,
                label = "Tautan",
                sublabel = "Tempel URL Google Drive, YouTube, atau lainnya",
                accent = Primary,
                onClick = onPickLink,
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AttachmentOption(
    icon: ImageVector,
    label: String,
    sublabel: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            // Paper, not `background` — the latter is transparent in dark mode, so the root gradient
            // would show through what is meant to be an opaque card.
            .background(BackgroundPaperLight)
            .border(1.dp, DividerLight, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(text = sublabel, style = MaterialTheme.typography.bodySmall, color = TextSecondaryLight)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextSecondaryLight,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun AddLinkDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var url by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Tautan", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(
                    text = "Tempel URL yang ingin kamu lampirkan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("https://…") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Primary,
                        unfocusedBorderColor = DividerLight,
                        cursorColor = Primary,
                    ),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(url) }, enabled = url.isNotBlank()) { Text("Tambah") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

// ---- Submit / withdraw ----

@Composable
private fun ActionBlock(
    uiState: AssignmentDetailUiState,
    onSubmit: () -> Unit,
    onUnsubmit: () -> Unit,
) {
    when {
        uiState.isEditable -> {
            Button(
                onClick = onSubmit,
                enabled = uiState.canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                if (uiState.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            uiState.status == SubmissionStatus.RETURNED -> "Kumpulkan Ulang"
                            uiState.assignment?.isPastDue == true -> "Kumpulkan (Terlambat)"
                            else -> "Kumpulkan"
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (uiState.assignment?.isPastDue == true) {
                Spacer(Modifier.height(8.dp))
                Note("Tenggat sudah lewat — pengumpulanmu akan ditandai terlambat.", Warning)
            }
        }

        // Still a draft, but the clock closed the window: nothing the student does here can reopen it.
        uiState.isDeadlineLocked ->
            Note("Tenggat sudah berakhir dan tugas ini tidak menerima keterlambatan.", Error)

        // Branch on the server's rule, not on `canUnsubmit`, which also goes false while the request
        // is in flight — the button has to stay put and spin rather than vanish mid-tap.
        uiState.assignment?.canUnsubmit == true -> {
            OutlinedButton(
                onClick = onUnsubmit,
                enabled = uiState.canUnsubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Error),
            ) {
                if (uiState.isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Error)
                } else {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Batalkan Pengumpulan", fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(8.dp))
            Note("Batalkan dulu kalau ingin mengubah jawaban. Setelah tenggat lewat, ini tidak bisa lagi.")
        }

        else -> Note(
            when (uiState.status) {
                SubmissionStatus.GRADED -> "Tugas ini sudah dinilai dan tidak dapat diubah lagi."
                SubmissionStatus.LATE ->
                    "Tugas ini dikumpulkan setelah tenggat, jadi tidak dapat ditarik kembali."

                else -> "Tenggat sudah lewat, jadi pengumpulan ini tidak dapat dibatalkan."
            },
        )
    }
}

@Composable
private fun UnsubmitConfirmDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Batalkan pengumpulan?", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                text = "Tugasmu kembali menjadi draf dan tidak dianggap terkumpul sampai kamu " +
                    "mengumpulkannya lagi sebelum tenggat.",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Batalkan", color = Error, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
    )
}

// ---- shared bits ----

@Composable
private fun BlockLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    )
}

@Composable
private fun Note(text: String, tint: Color? = null) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = tint ?: MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

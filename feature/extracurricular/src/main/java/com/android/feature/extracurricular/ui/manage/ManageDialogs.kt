package com.android.feature.extracurricular.ui.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.core.designsystem.components.TimePickerField
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.extracurricular.domain.model.ExtracurricularRole
import com.android.feature.extracurricular.domain.model.ExtracurricularSchedule
import com.android.feature.extracurricular.domain.model.MemberStatus
import com.android.feature.extracurricular.ui.components.ButtonCustom

/** Every form on this screen: a titled sheet with one primary action and a way out. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormSheet(
    title: String,
    subtitle: String?,
    confirmText: String,
    isSubmitting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    // A write in flight owns the sheet until it answers. Refusing the state change matters as much
    // as refusing the dismiss callback: a swipe down settles the sheet to Hidden on its own, and a
    // callback that then declines to close it would leave an invisible modal over the screen with
    // the user's typing trapped inside it.
    val sheetState = rememberModalBottomSheetState(
        confirmValueChange = { value -> value != SheetValue.Hidden || !isSubmitting },
    )
    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState,
        containerColor = BackgroundPaperLight,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            Text(
                text = title,
                fontFamily = CustomFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryLight,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    fontFamily = CustomFontFamily,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = TextSecondaryLight,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            content()
            Spacer(modifier = Modifier.height(20.dp))
            ButtonCustom(
                text = if (isSubmitting) "Menyimpan..." else confirmText,
                onClick = onConfirm,
                isFullWidth = true,
                enabled = !isSubmitting,
                animatedText = true,
            )
            Spacer(modifier = Modifier.height(4.dp))
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Batal",
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondaryLight,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SheetField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    capitalize: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(text = label, fontFamily = CustomFontFamily, fontSize = 13.sp) },
        placeholder = placeholder?.let {
            { Text(text = it, fontFamily = CustomFontFamily, fontSize = 14.sp, color = TextSecondaryLight) }
        },
        textStyle = TextStyle(fontFamily = CustomFontFamily, fontSize = 14.sp, color = TextPrimaryLight),
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(
            capitalization = if (capitalize) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
            imeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
        ),
    )
}

@Composable
private fun FieldError(message: String?) {
    if (message.isNullOrBlank()) return
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = message,
        fontFamily = CustomFontFamily,
        fontSize = 12.sp,
        color = Error,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RolePicker(
    selected: ExtracurricularRole,
    onSelect: (ExtracurricularRole) -> Unit,
) {
    Column {
        Text(
            text = "Peran",
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            color = TextSecondaryLight,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtracurricularRole.entries.forEach { role ->
                FilterChip(
                    selected = role == selected,
                    onClick = { onSelect(role) },
                    label = {
                        Text(text = role.label, fontFamily = CustomFontFamily, fontSize = 13.sp)
                    },
                    colors = FilterChipDefaults.filterChipColors(),
                )
            }
        }
    }
}

@Composable
fun RejectMemberSheet(
    dialog: ManageDialog.Reject,
    isSubmitting: Boolean,
    onNoteChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    FormSheet(
        title = "Tolak Pengajuan",
        subtitle = "Alasan ini akan dilihat oleh ${dialog.member.name}.",
        confirmText = "Tolak Pengajuan",
        isSubmitting = isSubmitting,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    ) {
        SheetField(
            label = "Alasan penolakan",
            value = dialog.note,
            onValueChange = onNoteChange,
            placeholder = "Contoh: kuota anggota sudah penuh",
            singleLine = false,
            minLines = 3,
        )
        FieldError(dialog.error)
    }
}

@Composable
fun MemberFormSheet(
    title: String,
    subtitle: String?,
    confirmText: String,
    draft: MemberDraft,
    isSubmitting: Boolean,
    /** False when editing an existing member: the server takes the name from their account. */
    isNameEditable: Boolean,
    onDraftChange: (MemberDraft) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    FormSheet(
        title = title,
        subtitle = subtitle,
        confirmText = confirmText,
        isSubmitting = isSubmitting,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    ) {
        if (isNameEditable) {
            SheetField(
                label = "Nama",
                value = draft.name,
                onValueChange = { onDraftChange(draft.copy(name = it)) },
                placeholder = "Nama lengkap",
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
        RolePicker(selected = draft.role, onSelect = { onDraftChange(draft.copy(role = it)) })
        Spacer(modifier = Modifier.height(12.dp))
        SheetField(
            label = "Sebutan (opsional)",
            value = draft.roleLabel,
            onValueChange = { onDraftChange(draft.copy(roleLabel = it)) },
            placeholder = "Contoh: Wakil Ketua",
        )
        FieldError(draft.error)
    }
}

@Composable
fun ScheduleFormSheet(
    dialog: ManageDialog.EditSchedule,
    onDraftChange: (ScheduleDraft) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val draft = dialog.draft
    FormSheet(
        title = if (dialog.index == null) "Tambah Jadwal" else "Ubah Jadwal",
        subtitle = null,
        confirmText = "Simpan",
        isSubmitting = false,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    ) {
        DayPicker(selected = draft.dayOfWeek, onSelect = { onDraftChange(draft.copy(dayOfWeek = it)) })
        Spacer(modifier = Modifier.height(12.dp))
        TimePickerField(
            label = "Jam mulai",
            value = draft.startTime,
            onTimeSelected = { onDraftChange(draft.copy(startTime = it)) },
        )
        Spacer(modifier = Modifier.height(12.dp))
        TimePickerField(
            label = "Jam selesai",
            value = draft.endTime,
            onTimeSelected = { onDraftChange(draft.copy(endTime = it)) },
        )
        Spacer(modifier = Modifier.height(12.dp))
        SheetField(
            label = "Lokasi (opsional)",
            value = draft.location,
            onValueChange = { onDraftChange(draft.copy(location = it)) },
            placeholder = "Contoh: Lapangan basket",
        )
        FieldError(draft.error)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayPicker(
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Column {
        Text(
            text = "Hari",
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            color = TextSecondaryLight,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtracurricularSchedule.DAYS.forEach { (day, label) ->
                FilterChip(
                    selected = day == selected,
                    onClick = { onSelect(day) },
                    label = { Text(text = label, fontFamily = CustomFontFamily, fontSize = 13.sp) },
                )
            }
        }
    }
}

@Composable
fun ProgramFormSheet(
    dialog: ManageDialog.EditProgram,
    isUploading: Boolean,
    onDraftChange: (ProgramDraft) -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val draft = dialog.draft
    FormSheet(
        title = if (dialog.index == null) "Tambah Program" else "Ubah Program",
        subtitle = null,
        confirmText = "Simpan",
        isSubmitting = isUploading,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    ) {
        SheetField(
            label = "Judul program",
            value = draft.title,
            onValueChange = { onDraftChange(draft.copy(title = it)) },
            placeholder = "Contoh: Latihan rutin mingguan",
        )
        Spacer(modifier = Modifier.height(12.dp))
        SheetField(
            label = "Deskripsi (opsional)",
            value = draft.description,
            onValueChange = { onDraftChange(draft.copy(description = it)) },
            singleLine = false,
            minLines = 3,
        )
        Spacer(modifier = Modifier.height(12.dp))
        ImageField(
            imageUrl = draft.imageUrl,
            isUploading = isUploading,
            onPick = onPickImage,
            onRemove = onRemoveImage,
        )
        FieldError(draft.error)
    }
}

/** The program's picture. The banner has its own copy on the Profil tab, laid out differently. */
@Composable
private fun ImageField(
    imageUrl: String?,
    isUploading: Boolean,
    onPick: () -> Unit,
    onRemove: () -> Unit,
) {
    Text(
        text = "Gambar (opsional)",
        fontFamily = CustomFontFamily,
        fontSize = 13.sp,
        color = TextSecondaryLight,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Primary.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isUploading -> CircularProgressIndicator()
            !imageUrl.isNullOrBlank() -> AsyncImage(
                model = imageUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )

            else -> Icon(
                imageVector = Icons.Outlined.Image,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(32.dp),
            )
        }
    }
    Row {
        TextButton(onClick = onPick, enabled = !isUploading) {
            Text(
                text = if (imageUrl.isNullOrBlank()) "Pilih Gambar" else "Ganti",
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Primary,
            )
        }
        if (!imageUrl.isNullOrBlank()) {
            TextButton(onClick = onRemove, enabled = !isUploading) {
                Text(
                    text = "Hapus",
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Error,
                )
            }
        }
    }
}

@Composable
fun FaqFormSheet(
    dialog: ManageDialog.EditFaq,
    onDraftChange: (FaqDraft) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val draft = dialog.draft
    FormSheet(
        title = if (dialog.index == null) "Tambah Pertanyaan" else "Ubah Pertanyaan",
        subtitle = null,
        confirmText = "Simpan",
        isSubmitting = false,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    ) {
        SheetField(
            label = "Pertanyaan",
            value = draft.question,
            onValueChange = { onDraftChange(draft.copy(question = it)) },
            placeholder = "Contoh: Apa syarat mendaftar?",
            singleLine = false,
            minLines = 2,
        )
        Spacer(modifier = Modifier.height(12.dp))
        SheetField(
            label = "Jawaban",
            value = draft.answer,
            onValueChange = { onDraftChange(draft.copy(answer = it)) },
            singleLine = false,
            minLines = 3,
        )
        FieldError(draft.error)
    }
}

@Composable
fun RemoveMemberDialog(
    dialog: ManageDialog.RemoveMember,
    isSubmitting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isRejected = dialog.member.status == MemberStatus.REJECTED
    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = BackgroundPaperLight,
        title = {
            Text(
                // Someone whose application was turned down never became a member, so there is
                // nothing to remove them from — what goes is the application itself.
                text = if (isRejected) "Hapus Pengajuan" else "Keluarkan Anggota",
                fontFamily = CustomFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = TextPrimaryLight,
            )
        },
        text = {
            Text(
                text = if (isRejected) {
                    "Hapus catatan pengajuan ${dialog.member.name} beserta alasan penolakannya? " +
                        "Ini tidak mengubah apa pun bagi mereka — mengajukan diri lagi tetap bisa."
                } else {
                    "Keluarkan ${dialog.member.name} dari ekstrakurikuler ini?"
                },
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                color = TextSecondaryLight,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isSubmitting) {
                Text(
                    text = if (isRejected) "Hapus" else "Keluarkan",
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = Error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(
                    text = "Batal",
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondaryLight,
                )
            }
        },
    )
}

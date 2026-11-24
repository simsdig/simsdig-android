package com.android.feature.letter.ui.request.form

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.TimePickerField
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning700
import com.android.feature.letter.R
import com.android.feature.letter.domain.model.request.FieldKind
import com.android.feature.letter.domain.model.request.RequestField
import com.android.feature.letter.domain.model.request.UploadRequirement
import com.android.feature.letter.ui.components.DatePickerField
import com.android.feature.letter.ui.components.DropdownField
import com.android.feature.letter.ui.components.DropdownOption
import com.android.feature.letter.ui.components.MultiPickerField
import com.android.feature.letter.ui.components.SectionCard
import com.android.feature.letter.ui.components.TextInputField

/** The signed-in applicant, locked first among the names a letter carries (CR-741). */
data class FormApplicant(val id: String, val name: String)

data class RequestFormActions(
    val onSubjectChange: (String) -> Unit,
    val onReasonChange: (String) -> Unit,
    val onAnswerChange: (key: String, value: String) -> Unit,
    val onBeginDateChange: (String) -> Unit,
    val onEndDateChange: (String) -> Unit,
    val onUseHoursChange: (Boolean) -> Unit,
    val onStartTimeChange: (String) -> Unit,
    val onEndTimeChange: (String) -> Unit,
    val onRecipientsChange: (List<DropdownOption<String>>) -> Unit,
    val onSearchRecipients: (String) -> Unit,
    /** Slot is a requirement key, or null for an extra. */
    val onScan: (slot: String?) -> Unit,
    val onPickFile: (slot: String?) -> Unit,
    val onRemoveAttachment: (FormAttachment) -> Unit,
    val onPrintedChange: (Boolean) -> Unit,
)

/**
 * The sections of a request form, in order: Judul and Keperluan, the type's fields, the date range
 * and hours of a dated type, the names, the required documents, extras and the print option.
 * [errors] and [notes] are keyed by [FormKeys] and field keys; a note is TU's remark on that item.
 */
@Composable
fun RequestFormSections(
    state: RequestFormState,
    errors: Map<String, String>,
    notes: Map<String, String>,
    recipientOptions: List<DropdownOption<String>>,
    applicant: FormApplicant?,
    isSearchingRecipients: Boolean,
    actions: RequestFormActions,
) {
    val type = state.type

    SectionCard(title = "Informasi Surat") {
        TextInputField(
            label = if (type == null) "Judul Surat" else "Judul (opsional)",
            value = state.subject,
            onValueChange = actions.onSubjectChange,
            placeholder = type?.name ?: "Contoh: Izin Sakit",
            isError = errors[FormKeys.SUBJECT] != null,
            errorMessage = errors[FormKeys.SUBJECT],
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        RevisionNote(notes[FormKeys.SUBJECT])
        Spacer(Modifier.height(16.dp))
        TextInputField(
            label = "Keperluan",
            value = state.reason,
            onValueChange = actions.onReasonChange,
            placeholder = "Jelaskan keperluan surat ini...",
            isError = errors[FormKeys.REASON] != null,
            errorMessage = errors[FormKeys.REASON],
            minLines = 3,
            maxLines = 5,
            singleLine = false,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        RevisionNote(notes[FormKeys.REASON])
    }

    if (type != null && type.fields.isNotEmpty()) {
        SectionCard(title = "Isian ${type.name}") {
            type.fields.forEachIndexed { index, field ->
                if (index > 0) Spacer(Modifier.height(16.dp))
                RequestFieldInput(
                    field = field,
                    state = state,
                    error = errors[field.key],
                    note = notes[field.key],
                    onAnswerChange = actions.onAnswerChange,
                )
            }
        }
    }

    if (state.datesRequired) {
        SectionCard(title = "Waktu Pelaksanaan") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DatePickerField(
                    label = "Tanggal Mulai",
                    value = state.beginDate,
                    onDateSelected = actions.onBeginDateChange,
                    isError = errors[FormKeys.BEGIN_DATE] != null,
                    errorMessage = errors[FormKeys.BEGIN_DATE],
                    modifier = Modifier.weight(1f),
                )
                DatePickerField(
                    label = "Tanggal Selesai",
                    value = state.endDate,
                    onDateSelected = actions.onEndDateChange,
                    isError = errors[FormKeys.END_DATE] != null,
                    errorMessage = errors[FormKeys.END_DATE],
                    modifier = Modifier.weight(1f),
                )
            }
            if (state.offersHours) {
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Jam tertentu",
                        fontSize = 14.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = state.useHours, onCheckedChange = actions.onUseHoursChange)
                }
                if (state.useHours) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TimePickerField(
                            label = "Jam Mulai",
                            value = state.startTime,
                            onTimeSelected = actions.onStartTimeChange,
                            isError = errors[FormKeys.HOURS] != null,
                            modifier = Modifier.weight(1f),
                        )
                        TimePickerField(
                            label = "Jam Selesai",
                            value = state.endTime,
                            onTimeSelected = actions.onEndTimeChange,
                            isError = errors[FormKeys.HOURS] != null,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    FieldMessage(errors[FormKeys.HOURS], isError = true)
                }
            }
        }
    }

    if (state.namesPeople) {
        SectionCard(title = "Nama dalam Surat") {
            MultiPickerField(
                label = "Nama dalam Surat",
                selectedOptions = state.recipients,
                options = recipientOptions,
                onValuesChanged = actions.onRecipientsChange,
                placeholder = "Cari nama...",
                isError = errors[FormKeys.RECIPIENTS] != null,
                errorMessage = errors[FormKeys.RECIPIENTS],
                lockedOption = applicant?.let { DropdownOption(it.id, it.name) },
                onSearchQueryChange = actions.onSearchRecipients,
                isSearching = isSearchingRecipients,
            )
        }
    }

    if (type != null && type.uploadRequirements.isNotEmpty()) {
        SectionCard(title = "Dokumen persyaratan") {
            type.uploadRequirements.forEachIndexed { index, requirement ->
                if (index > 0) Spacer(Modifier.height(12.dp))
                UploadRequirementRow(
                    requirement = requirement,
                    files = state.attachmentsFor(requirement.key),
                    isUploading = state.pendingFor(requirement.key) > 0,
                    canAdd = state.remainingSlots > 0,
                    error = errors[FormKeys.upload(requirement.key)],
                    note = notes[FormKeys.upload(requirement.key)],
                    onScan = { actions.onScan(requirement.key) },
                    onPick = { actions.onPickFile(requirement.key) },
                    onRemove = actions.onRemoveAttachment,
                )
            }
            FieldMessage(errors[FormKeys.ATTACHMENTS], isError = true)
        }
    }

    SectionCard(title = if (type == null || type.uploadRequirements.isEmpty()) "Lampiran" else "Lampiran lain") {
        ExtrasRow(
            files = state.extras,
            isUploading = state.pendingFor(null) > 0,
            canAdd = state.remainingSlots > 0,
            error = if (type?.uploadRequirements.isNullOrEmpty()) errors[FormKeys.ATTACHMENTS] else null,
            onScan = { actions.onScan(null) },
            onPick = { actions.onPickFile(null) },
            onRemove = actions.onRemoveAttachment,
        )
    }

    SectionCard(title = "Opsi Cetak") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { actions.onPrintedChange(!state.isPrinted) }
                .padding(vertical = 4.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = state.isPrinted, onCheckedChange = actions.onPrintedChange)
            Text(
                text = "Ambil fisik surat di Tata Usaha",
                fontSize = 14.sp,
                fontFamily = CustomFontFamily,
                color = TextPrimaryLight,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/** One input per [FieldKind]. */
@Composable
fun RequestFieldInput(
    field: RequestField,
    state: RequestFormState,
    error: String?,
    note: String?,
    onAnswerChange: (key: String, value: String) -> Unit,
) {
    val label = if (field.required) field.label else "${field.label} (opsional)"
    val value = state.answer(field.key)
    Column(Modifier.fillMaxWidth()) {
        when (field.kind) {
            FieldKind.TEXT, FieldKind.EMAIL, FieldKind.PHONE -> TextInputField(
                label = label,
                value = value,
                onValueChange = { onAnswerChange(field.key, it) },
                helperText = field.helperText,
                isError = error != null,
                errorMessage = error,
                keyboardOptions = KeyboardOptions(
                    capitalization = if (field.kind == FieldKind.TEXT) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
                    keyboardType = when (field.kind) {
                        FieldKind.EMAIL -> KeyboardType.Email
                        FieldKind.PHONE -> KeyboardType.Phone
                        else -> KeyboardType.Text
                    },
                ),
            )
            FieldKind.TEXTAREA -> TextInputField(
                label = label,
                value = value,
                onValueChange = { onAnswerChange(field.key, it) },
                helperText = field.helperText,
                isError = error != null,
                errorMessage = error,
                minLines = 3,
                maxLines = 6,
                singleLine = false,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            FieldKind.NUMBER -> TextInputField(
                label = label,
                value = value,
                onValueChange = { input -> onAnswerChange(field.key, input.filterIndexed { i, c -> c.isDigit() || (i == 0 && c == '-') }) },
                helperText = field.helperText,
                isError = error != null,
                errorMessage = error,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            FieldKind.SELECT -> DropdownField(
                label = label,
                selectedValue = value.takeIf { it.isNotEmpty() },
                options = field.options.map { DropdownOption(it, it) },
                onValueSelected = { onAnswerChange(field.key, it) },
                isError = error != null,
                errorMessage = error,
                placeholder = "Pilih salah satu",
            )
            FieldKind.DATE -> DatePickerField(
                label = label,
                value = value,
                onDateSelected = { onAnswerChange(field.key, it) },
                isError = error != null,
                errorMessage = error,
                modifier = Modifier.fillMaxWidth(),
            )
            FieldKind.TIME -> TimePickerField(
                label = label,
                value = value,
                onTimeSelected = { onAnswerChange(field.key, it) },
                isError = error != null,
                errorMessage = error,
                modifier = Modifier.fillMaxWidth(),
            )
            FieldKind.DATE_RANGE -> {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontFamily = CustomFontFamily,
                    color = TextSecondaryLight,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DatePickerField(
                        label = "Tanggal Mulai",
                        value = state.answer(rangeStartKey(field.key)),
                        onDateSelected = { onAnswerChange(rangeStartKey(field.key), it) },
                        isError = error != null,
                        modifier = Modifier.weight(1f),
                    )
                    DatePickerField(
                        label = "Tanggal Selesai",
                        value = state.answer(rangeEndKey(field.key)),
                        onDateSelected = { onAnswerChange(rangeEndKey(field.key), it) },
                        isError = error != null,
                        modifier = Modifier.weight(1f),
                    )
                }
                FieldMessage(error, isError = true)
                FieldMessage(field.helperText, isError = false)
            }
        }
        RevisionNote(note)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UploadRequirementRow(
    requirement: UploadRequirement,
    files: List<FormAttachment>,
    isUploading: Boolean,
    canAdd: Boolean,
    error: String?,
    note: String?,
    onScan: () -> Unit,
    onPick: () -> Unit,
    onRemove: (FormAttachment) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (error != null) Error else DividerLight),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = requirement.label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CustomFontFamily,
                    color = TextPrimaryLight,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (requirement.required) "Wajib" else "Opsional",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = CustomFontFamily,
                    color = if (requirement.required) Error else TextSecondaryLight,
                )
            }
            requirement.description?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    fontSize = 12.sp,
                    fontFamily = CustomFontFamily,
                    color = TextSecondaryLight,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            FileChips(files, isUploading, onRemove)
            UploadButtons(canAdd = canAdd && !isUploading, onScan = onScan, onPick = onPick)
            FieldMessage(error, isError = true)
            RevisionNote(note)
        }
    }
}

@Composable
private fun ExtrasRow(
    files: List<FormAttachment>,
    isUploading: Boolean,
    canAdd: Boolean,
    error: String?,
    onScan: () -> Unit,
    onPick: () -> Unit,
    onRemove: (FormAttachment) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = "Pdf, JPEG atau PNG, maksimal 2 MB per file, paling banyak ${RequestFormState.MAX_ATTACHMENTS} file.",
            fontSize = 12.sp,
            fontFamily = CustomFontFamily,
            color = TextSecondaryLight,
        )
        FileChips(files, isUploading, onRemove)
        UploadButtons(canAdd = canAdd, onScan = onScan, onPick = onPick)
        FieldMessage(error, isError = true)
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun FileChips(files: List<FormAttachment>, isUploading: Boolean, onRemove: (FormAttachment) -> Unit) {
    if (files.isNotEmpty()) {
        FlowRow(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            files.forEach { file ->
                InputChip(
                    selected = false,
                    onClick = {},
                    label = { Text(file.fileName, maxLines = 1, fontSize = 12.sp, fontFamily = CustomFontFamily) },
                    trailingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close_24),
                            contentDescription = "Hapus ${file.fileName}",
                            modifier = Modifier.size(18.dp).clickable { onRemove(file) },
                        )
                    },
                )
            }
        }
    }
    if (isUploading) {
        Text(
            text = "Sedang mengunggah...",
            fontSize = 12.sp,
            fontFamily = CustomFontFamily,
            color = Primary,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun UploadButtons(canAdd: Boolean, onScan: () -> Unit, onPick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onScan, enabled = canAdd, modifier = Modifier.weight(1f)) {
            Text("Pindai", fontFamily = CustomFontFamily)
        }
        OutlinedButton(onClick = onPick, enabled = canAdd, modifier = Modifier.weight(1f)) {
            Text("Pilih file", fontFamily = CustomFontFamily)
        }
    }
}

@Composable
private fun FieldMessage(message: String?, isError: Boolean) {
    if (message.isNullOrBlank()) return
    Text(
        text = message,
        fontSize = 12.sp,
        fontFamily = CustomFontFamily,
        color = if (isError) Error else TextSecondaryLight,
        modifier = Modifier.padding(top = 4.dp, start = 4.dp),
    )
}

/** TU's remark on one item of a returned request. */
@Composable
fun RevisionNote(note: String?) {
    if (note.isNullOrBlank()) return
    Text(
        text = "Catatan TU: $note",
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = CustomFontFamily,
        color = Warning700,
        modifier = Modifier.padding(top = 4.dp, start = 4.dp),
    )
}

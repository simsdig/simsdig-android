package com.android.feature.letter.ui.revise

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.letter.R
import com.android.feature.letter.ui.components.ButtonCustom
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.Dimens
import com.android.feature.letter.ui.components.DatePickerField
import com.android.feature.letter.ui.components.DropdownField
import com.android.core.designsystem.components.FileUpload
import com.android.feature.letter.ui.components.LoadingOverlay
import com.android.feature.letter.ui.components.DropdownOption
import com.android.feature.letter.ui.components.MultiPickerField
import com.android.feature.letter.ui.components.SectionCard
import com.android.feature.letter.ui.components.TextInputField
import com.android.core.designsystem.components.TimePickerField
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.ui.create.LetterApplicant
import com.android.feature.letter.ui.create.LetterAttachmentForm
import com.android.feature.letter.ui.create.LetterFormState
import com.android.feature.letter.ui.create.MAX_LETTER_ATTACHMENTS
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.TextPrimaryLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LetterReviseContent(
    uiState: LetterReviseUiState,
    actions: LetterReviseActions,
    onPickAttachment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Perbaiki Surat",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                },
                navigationIcon = {
                    IconButton(onClick = actions.onNavigateBack) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_back),
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BackgroundPaperLight
                )
            )
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // One bounded column for the whole form, the same choice as the submit form so the two
            // stay identical on a tablet: capping the column caps the SectionCards with it, and the
            // inner caps of FileUpload/TimePickerField become no-ops inside it.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(scrollState)
                    .imePadding()
                    .contentWidth()
                    .padding(
                        horizontal = 20.dp,
                        vertical = Dimens.HEADER_SPACING
                    ),
                verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING)
            ) {
                val letterType = uiState.formState.letterType
                val showDateFields = letterType == LetterType.DISPENSATION || letterType == LetterType.DUTY_ASSIGNMENT || letterType == LetterType.CUSTOM
                val showSingleDateField = letterType == LetterType.EXIT_PERMIT
                val showTimeFields = letterType == LetterType.EXIT_PERMIT || letterType == LetterType.CUSTOM
                val showWaktuPelaksanaanSection = showDateFields || showTimeFields || showSingleDateField

                SectionCard(title = "Informasi Surat") {
                    // Read-only/Disabled Dropdown for Letter Type
                    DropdownField(
                        label = "Jenis Surat",
                        selectedValue = uiState.formState.letterType,
                        options = uiState.letterTypeOptions,
                        onValueSelected = { }, // No-op
                        isError = uiState.formErrors.letterType != null,
                        errorMessage = uiState.formErrors.letterType,
                        showIconInDropdown = false, // Hide arrow to indicate read-only
                        placeholder = "Jenis surat"
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    TextInputField(
                        label = "Judul Surat",
                        value = uiState.formState.title,
                        onValueChange = { actions.onUpdateTitle(it) },
                        placeholder = "Contoh: Izin Sakit",
                        isError = uiState.formErrors.title != null,
                        errorMessage = uiState.formErrors.title,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    TextInputField(
                        label = "Keterangan",
                        value = uiState.formState.description,
                        onValueChange = { actions.onUpdateDescription(it) },
                        placeholder = "Jelaskan detail keperluan surat ini...",
                        isError = uiState.formErrors.description != null,
                        errorMessage = uiState.formErrors.description,
                        minLines = 3,
                        maxLines = 5,
                        singleLine = false,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                    )
                }

                if (showWaktuPelaksanaanSection) {
                    SectionCard(title = "Waktu Pelaksanaan") {
                        if (showSingleDateField) {
                            DatePickerField(
                                label = "Tanggal Izin",
                                value = uiState.formState.startDate,
                                onDateSelected = {
                                    actions.onSelectStartDate(it)
                                    actions.onSelectEndDate(it)
                                },
                                isError = uiState.formErrors.startDate != null,
                                errorMessage = uiState.formErrors.startDate,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        if (showDateFields) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                DatePickerField(
                                    label = "Tanggal Mulai",
                                    value = uiState.formState.startDate,
                                    onDateSelected = { actions.onSelectStartDate(it) },
                                    isError = uiState.formErrors.startDate != null,
                                    errorMessage = uiState.formErrors.startDate,
                                    modifier = Modifier.weight(1f)
                                )

                                DatePickerField(
                                    label = "Tanggal Selesai",
                                    value = uiState.formState.endDate,
                                    onDateSelected = { actions.onSelectEndDate(it) },
                                    isError = uiState.formErrors.endDate != null,
                                    errorMessage = uiState.formErrors.endDate,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (showDateFields && showTimeFields) {
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        if (showTimeFields) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                TimePickerField(
                                    label = "Jam Mulai",
                                    value = uiState.formState.startTime,
                                    onTimeSelected = { actions.onSelectStartTime(it) },
                                    isError = uiState.formErrors.startTime != null,
                                    errorMessage = uiState.formErrors.startTime,
                                    modifier = Modifier.weight(1f)
                                )

                                TimePickerField(
                                    label = "Jam Selesai",
                                    value = uiState.formState.endTime,
                                    onTimeSelected = { actions.onSelectEndTime(it) },
                                    isError = uiState.formErrors.endTime != null,
                                    errorMessage = uiState.formErrors.endTime,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Section 3: the names the letter carries — the applicant among them, locked in
                // front, since they are one of them now (CR-741).
                SectionCard(title = "Nama dalam Surat") {
                    MultiPickerField(
                        label = "Nama dalam Surat",
                        selectedValues = uiState.formState.ccList,
                        options = uiState.studentOptions,
                        onValuesChanged = { actions.onUpdateCcList(it) },
                        placeholder = "Cari nama siswa...",
                        isError = uiState.formErrors.cc != null,
                        errorMessage = uiState.formErrors.cc,
                        lockedOption = uiState.applicant?.let { DropdownOption(it.id, it.name) }
                    )
                }

                // Section 4: Lampiran
                SectionCard(
                    title = "Lampiran Pendukung (Opsional) (${uiState.formState.attachments.size}/$MAX_LETTER_ATTACHMENTS)"
                ) {
                    if (uiState.isUploadingAttachment) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Sedang mengupload lampiran...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimaryLight
                            )
                        }
                    } else {
                        val hasAttachment = uiState.formState.attachments.isNotEmpty()

                        uiState.formState.attachments.forEachIndexed { index, attachment ->
                            if (index > 0) Spacer(modifier = Modifier.height(12.dp))
                            TextInputField(
                                label = "File Terlampir",
                                value = attachment.fileName,
                                onValueChange = {},
                                readOnly = true,
                                trailingIcon = {
                                    IconButton(onClick = { actions.onRemoveAttachment(index) }) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_close_24),
                                            contentDescription = "Hapus",
                                            tint = TextPrimaryLight
                                        )
                                    }
                                }
                            )
                        }

                        if (uiState.formState.attachments.size < MAX_LETTER_ATTACHMENTS) {
                            if (hasAttachment) {
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                            FileUpload(
                                title = if (hasAttachment) "Tambah Lampiran" else "Upload Dokumen",
                                subtitle = "Format File PNG, JPEG, JPG atau PDF (Maks. 5MB, maks. $MAX_LETTER_ATTACHMENTS file)",
                                onClick = onPickAttachment
                            )
                        }
                    }
                }

                // Section 5: Ambil surat di tempat
                SectionCard(title = "Opsi Cetak") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { actions.onUpdateIsPrinted(!uiState.formState.isPrinted) }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = uiState.formState.isPrinted,
                            onCheckedChange = {
                                actions.onUpdateIsPrinted(it)
                            }
                        )

                        Text(
                            text = "Ambil fisik surat di Tata Usaha",
                            fontSize = 14.sp,
                            fontFamily = CustomFontFamily,
                            color = TextPrimaryLight,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                ButtonCustom(
                    text = "Kirim Perbaikan",
                    onClick = actions.onSubmit,
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(24.dp))
            }

            LoadingOverlay(
                isLoading = uiState.isLoading || uiState.isSubmitting,
                message = if (uiState.isLoading) "Memuat data..." else "Sedang mengirim..."
            )
        }
    }
}

@AdaptivePreviews
@Composable
private fun LetterReviseContentPreview() {
    CoreAppTheme(darkTheme = false) {
        LetterReviseContent(
            uiState = LetterReviseUiState(
                formState = LetterFormState(
                    letterType = LetterType.EXIT_PERMIT,
                    title = "Izin Keluar Sekolah",
                    description = "Kontrol ke dokter, kembali sebelum jam terakhir.",
                    startDate = "2026-08-12",
                    endDate = "2026-08-12",
                    startTime = "09:30",
                    endTime = "11:00",
                    attachments = listOf(
                        LetterAttachmentForm(
                            fileName = "rujukan.pdf",
                            key = "core/letters/1/rujukan.pdf",
                            type = "DOCUMENT"
                        )
                    )
                ),
                letterTypeOptions = LetterType.entries.map { DropdownOption(it, it.label) },
                applicant = LetterApplicant(id = "u1", name = "Siti Rahma")
            ),
            actions = LetterReviseActions(
                onUpdateTitle = {},
                onUpdateDescription = {},
                onUpdateCcList = {},
                onUpdateIsPrinted = {},
                onSelectStartDate = {},
                onSelectEndDate = {},
                onSelectStartTime = {},
                onSelectEndTime = {},
                onRemoveAttachment = {},
                onSubmit = {},
                onNavigateBack = {}
            ),
            onPickAttachment = {}
        )
    }
}

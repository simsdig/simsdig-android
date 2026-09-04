package com.android.feature.letter.ui.create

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
import com.android.feature.letter.ui.components.DatePickerField
import com.android.feature.letter.ui.components.DropdownField
import com.android.feature.letter.ui.components.LoadingOverlay
import com.android.feature.letter.ui.components.DropdownOption
import com.android.feature.letter.ui.components.MultiPickerField
import com.android.feature.letter.ui.components.SectionCard
import com.android.feature.letter.ui.components.TextInputField
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.TimePickerField
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.components.FileUpload
import com.android.feature.letter.domain.model.LetterType
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.TextPrimaryLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LetterCreateContent(
    uiState: LetterCreateUiState,
    actions: LetterCreateActions,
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
                        "Buat Surat Baru",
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
            // One bounded column for the whole form, deliberately: the fields sit inside
            // SectionCards, so capping each field on its own would leave the card chrome spanning
            // the window with a 640dp input floating in the middle of it. Capping the column caps
            // the cards too, and turns the inner caps of FileUpload/TimePickerField into no-ops.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(scrollState)
                    .imePadding()
                    .contentWidth()
                    .padding(
                        horizontal = Dimens.CONTENT_HORIZONTAL_PADDING,
                        vertical = Dimens.HEADER_SPACING
                    ),
                verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING)
            ) {
                val letterType = uiState.formState.letterType
                val showDateFields = letterType == LetterType.DISPENSATION ||
                        letterType == LetterType.DUTY_ASSIGNMENT ||
                        letterType == LetterType.CUSTOM
                val showSingleDateField = letterType == LetterType.EXIT_PERMIT
                val showTimeFields =
                    letterType == LetterType.EXIT_PERMIT || letterType == LetterType.CUSTOM
                val showWaktuPelaksanaanSection =
                    showDateFields || showTimeFields || showSingleDateField

                SectionCard(title = "Informasi Surat") {
                    DropdownField(
                        label = "Jenis Surat",
                        selectedValue = uiState.formState.letterType,
                        options = uiState.letterTypeOptions,
                        onValueSelected = { type -> actions.onUpdateLetterType(type) },
                        isError = uiState.formErrors.letterType != null,
                        errorMessage = uiState.formErrors.letterType,
                        showIconInDropdown = true,
                        placeholder = "Pilih jenis keperluan surat"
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
                    title = "Lampiran Pendukung (${uiState.formState.attachments.size}/$MAX_LETTER_ATTACHMENTS)"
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
                            if (uiState.formState.attachments.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                            FileUpload(
                                title = "Upload Dokumen",
                                subtitle = "Format File PNG, JPEG, JPG atau PDF (Maks. 5MB, maks. $MAX_LETTER_ATTACHMENTS file)",
                                onClick = onPickAttachment,
                                isError = uiState.formErrors.attachment != null,
                                errorMessage = uiState.formErrors.attachment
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
                    text = if (uiState.isSubmitting) "Mengirim..." else "Kirim Pengajuan",
                    onClick = actions.onSubmit,
                    enabled = !uiState.isSubmitting && !uiState.isUploadingAttachment,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(24.dp))
            }

            if (uiState.isSubmitting) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(enabled = false, onClick = {})
                )
            }

            LoadingOverlay(
                isLoading = uiState.isSubmitting,
                message = "Sedang mengirim..."
            )
        }
    }
}

@AdaptivePreviews
@Composable
private fun LetterCreateContentPreview() {
    CoreAppTheme(darkTheme = false) {
        LetterCreateContent(
            uiState = LetterCreateUiState(
                formState = LetterFormState(
                    letterType = LetterType.DISPENSATION,
                    title = "Izin Lomba Robotik",
                    description = "Mengikuti seleksi tim robotik tingkat provinsi.",
                    startDate = "2026-08-12",
                    endDate = "2026-08-13",
                    attachments = listOf(
                        LetterAttachmentForm(
                            fileName = "surat-undangan.pdf",
                            key = "core/letters/1/surat-undangan.pdf",
                            type = "DOCUMENT"
                        )
                    )
                ),
                letterTypeOptions = LetterType.entries.map { DropdownOption(it, it.label) },
                applicant = LetterApplicant(id = "u1", name = "Siti Rahma")
            ),
            actions = LetterCreateActions(
                onUpdateLetterType = {},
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

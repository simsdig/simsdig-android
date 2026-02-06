package com.android.coreapp.ui.screen.letter.create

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
import com.android.coreapp.R
import com.android.coreapp.ui.components.ButtonCustom
import com.android.coreapp.ui.components.DatePickerField
import com.android.coreapp.ui.components.TimePickerField
import com.android.coreapp.ui.components.Dimens
import com.android.coreapp.ui.components.DropdownField
import com.android.coreapp.ui.screen.letter.components.SectionCard
import com.android.coreapp.ui.components.TextInputField
import com.android.coreapp.ui.components.LoadingOverlay
import com.android.coreapp.ui.components.MultiPickerField
import com.android.coreapp.ui.components.FileUpload
import com.android.coreapp.ui.screen.letter.components.LetterType
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.TextPrimaryLight

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LetterCreateContent(
    uiState: LetterCreateUiState,
    onEvent: (LetterCreateEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            scope.launch(Dispatchers.IO) {
                val contentResolver = context.contentResolver

                var fileName = "unknown_file"
                var fileSize: Long = 0
                val mimeType = contentResolver.getType(it) ?: "application/octet-stream"

                contentResolver.query(it, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIndex != -1) {
                            fileName = cursor.getString(nameIndex)
                        }
                        if (sizeIndex != -1) {
                            fileSize = cursor.getLong(sizeIndex)
                        }
                    }
                }

                val allowedMimeTypes =
                    listOf("application/pdf", "image/jpeg", "image/png", "image/jpg")
                if (mimeType !in allowedMimeTypes) {
                    onEvent(LetterCreateEvent.ValidationError("Format file tidak didukung."))
                    return@launch
                }

                val maxSizeBytes = 5 * 1024 * 1024
                if (fileSize > maxSizeBytes) {
                    onEvent(LetterCreateEvent.ValidationError("Ukuran file terlalu besar. Maksimal 5MB."))
                    return@launch
                }

                context.contentResolver.openInputStream(it)?.use { inputStream ->
                    val bytes = inputStream.readBytes()
                    onEvent(LetterCreateEvent.PickAttachment(bytes, fileName, mimeType))
                }
            }
        }
    }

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
                    IconButton(onClick = { onEvent(LetterCreateEvent.NavigateBack) }) {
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(scrollState)
                    .imePadding()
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
                        onValueSelected = { type -> onEvent(LetterCreateEvent.UpdateLetterType(type)) },
                        isError = uiState.formErrors.letterType != null,
                        errorMessage = uiState.formErrors.letterType,
                        showIconInDropdown = true,
                        placeholder = "Pilih jenis keperluan surat"
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    TextInputField(
                        label = "Judul Surat",
                        value = uiState.formState.title,
                        onValueChange = { onEvent(LetterCreateEvent.UpdateTitle(it)) },
                        placeholder = "Contoh: Izin Sakit",
                        isError = uiState.formErrors.title != null,
                        errorMessage = uiState.formErrors.title,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    TextInputField(
                        label = "Keterangan",
                        value = uiState.formState.description,
                        onValueChange = { onEvent(LetterCreateEvent.UpdateDescription(it)) },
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
                                    onEvent(LetterCreateEvent.SelectStartDate(it))
                                    onEvent(LetterCreateEvent.SelectEndDate(it))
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
                                    onDateSelected = { onEvent(LetterCreateEvent.SelectStartDate(it)) },
                                    isError = uiState.formErrors.startDate != null,
                                    errorMessage = uiState.formErrors.startDate,
                                    modifier = Modifier.weight(1f)
                                )

                                DatePickerField(
                                    label = "Tanggal Selesai",
                                    value = uiState.formState.endDate,
                                    onDateSelected = { onEvent(LetterCreateEvent.SelectEndDate(it)) },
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
                                    onTimeSelected = { onEvent(LetterCreateEvent.SelectStartTime(it)) },
                                    isError = uiState.formErrors.startTime != null,
                                    errorMessage = uiState.formErrors.startTime,
                                    modifier = Modifier.weight(1f)
                                )

                                TimePickerField(
                                    label = "Jam Selesai",
                                    value = uiState.formState.endTime,
                                    onTimeSelected = { onEvent(LetterCreateEvent.SelectEndTime(it)) },
                                    isError = uiState.formErrors.endTime != null,
                                    errorMessage = uiState.formErrors.endTime,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Section 3: Penerima Surat
                SectionCard(title = "Penerima Surat") {
                    MultiPickerField(
                        label = "Tembusan (CC)",
                        selectedValues = uiState.formState.ccList,
                        options = uiState.studentOptions,
                        onValuesChanged = { onEvent(LetterCreateEvent.UpdateCcList(it)) },
                        placeholder = "Cari nama siswa..."
                    )
                }

                // Section 4: Lampiran
                SectionCard(
                    title = "Lampiran Pendukung"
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
                    } else if (uiState.formState.attachmentFileName.isNotEmpty()) {
                        TextInputField(
                            label = "File Terlampir",
                            value = uiState.formState.attachmentFileName,
                            onValueChange = {},
                            readOnly = true,
                            isError = uiState.formErrors.attachment != null,
                            errorMessage = uiState.formErrors.attachment,
                            trailingIcon = {
                                IconButton(onClick = { onEvent(LetterCreateEvent.RemoveAttachment) }) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_close_24),
                                        contentDescription = "Hapus",
                                        tint = TextPrimaryLight
                                    )
                                }
                            }
                        )
                    } else {
                        FileUpload(
                            title = "Upload Dokumen",
                            subtitle = "Format File PNG, JPEG, JPG atau PDF(Maks. 5MB)",
                            onClick = {
                                filePickerLauncher.launch("*/*")
                            },
                            isError = uiState.formErrors.attachment != null,
                            errorMessage = uiState.formErrors.attachment
                        )
                    }
                }

                // Section 5: Ambil surat di tempat
                SectionCard(title = "Opsi Cetak") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onEvent(LetterCreateEvent.UpdateIsPrinted(!uiState.formState.isPrinted)) }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = uiState.formState.isPrinted,
                            onCheckedChange = {
                                onEvent(LetterCreateEvent.UpdateIsPrinted(it))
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
                    onClick = { onEvent(LetterCreateEvent.SubmitLetter) },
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

                
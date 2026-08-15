package com.android.feature.achievement.ui.create

import androidx.compose.foundation.background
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.components.FileUpload
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.achievement.R
import com.android.feature.achievement.domain.model.AchievementRank
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.ui.components.ButtonCustom
import com.android.feature.achievement.ui.components.DatePickerField
import com.android.feature.achievement.ui.components.DropdownField
import com.android.feature.achievement.ui.components.LoadingOverlay
import com.android.feature.achievement.ui.components.MultiPickerField
import com.android.feature.achievement.ui.components.TextInputField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementCreateContent(
    uiState: AchievementCreateUiState,
    actions: AchievementCreateActions,
    onPickPhoto: () -> Unit,
    onPickAttachment: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Ajukan Prestasi",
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(
                        horizontal = Dimens.CONTENT_HORIZONTAL_PADDING,
                        vertical = Dimens.HEADER_SPACING
                    ),
                verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING)
            ) {
                val form = uiState.formState

                FormSection(title = "Informasi Prestasi") {
                    DropdownField(
                        label = "Jenis Prestasi",
                        selectedValue = form.participantType,
                        options = uiState.participantTypeOptions,
                        onValueSelected = actions.onUpdateParticipantType,
                        isError = uiState.formErrors.participantType != null,
                        errorMessage = uiState.formErrors.participantType,
                        placeholder = "Pilih jenis prestasi"
                    )

                    // A school award belongs to the school, not to anyone in it, so the member
                    // picker is replaced by the note explaining why there is nothing to pick.
                    if (form.participantType == ParticipantType.SCHOOL) {
                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Prestasi sekolah tidak punya peserta perorangan dan langsung " +
                                "tercatat sebagai disetujui.",
                            fontFamily = CustomFontFamily,
                            fontSize = 12.sp,
                            color = TextSecondaryLight
                        )
                    }

                    if (form.participantType == ParticipantType.TEAM) {
                        Spacer(modifier = Modifier.height(16.dp))

                        MultiPickerField(
                            label = "Anggota Tim",
                            selectedValues = form.members,
                            options = uiState.memberCandidates,
                            onValuesChanged = actions.onUpdateMembers,
                            placeholder = "Pilih anggota tim lainnya",
                            isError = uiState.formErrors.members != null,
                            errorMessage = uiState.formErrors.members
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Kamu otomatis ikut sebagai anggota. Pilih minimal 1 anggota lain.",
                            fontFamily = CustomFontFamily,
                            fontSize = 12.sp,
                            color = TextSecondaryLight
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    DropdownField(
                        label = "Bidang",
                        selectedValue = form.type,
                        options = uiState.typeOptions,
                        onValueSelected = actions.onUpdateType,
                        isError = uiState.formErrors.type != null,
                        errorMessage = uiState.formErrors.type,
                        placeholder = "Pilih bidang prestasi"
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    DropdownField(
                        label = "Tingkat",
                        selectedValue = form.level,
                        options = uiState.levelOptions,
                        onValueSelected = actions.onUpdateLevel,
                        isError = uiState.formErrors.level != null,
                        errorMessage = uiState.formErrors.level,
                        placeholder = "Pilih tingkat prestasi"
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    TextInputField(
                        label = "Nama Prestasi",
                        value = form.name,
                        onValueChange = actions.onUpdateName,
                        placeholder = "Contoh: Juara 1 Olimpiade Sains Provinsi",
                        isError = uiState.formErrors.name != null,
                        errorMessage = uiState.formErrors.name,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    TextInputField(
                        label = "Penyelenggara",
                        value = form.organizer,
                        onValueChange = actions.onUpdateOrganizer,
                        placeholder = "Contoh: Dinas Pendidikan Provinsi",
                        isError = uiState.formErrors.organizer != null,
                        errorMessage = uiState.formErrors.organizer,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    TextInputField(
                        label = "Peringkat",
                        value = form.rank,
                        onValueChange = actions.onUpdateRank,
                        placeholder = "Contoh: 1",
                        helperText = "Isi 0 bila prestasi ini tidak punya peringkat",
                        isError = uiState.formErrors.rank != null,
                        errorMessage = uiState.formErrors.rank,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Checkbox and field are one value: ticking it types the 0, and typing a 0
                    // ticks it. Nothing is disabled — the 0 has to stay visible and editable.
                    val isNoRank = AchievementRank.parse(form.rank) == AchievementRank.NONE

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { actions.onUpdateNoRank(!isNoRank) }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isNoRank,
                            onCheckedChange = actions.onUpdateNoRank
                        )

                        Text(
                            text = "Tidak ada peringkat",
                            fontSize = 14.sp,
                            fontFamily = CustomFontFamily,
                            color = TextPrimaryLight,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    DatePickerField(
                        label = "Tanggal Perolehan",
                        value = form.date,
                        onDateSelected = actions.onSelectDate,
                        isError = uiState.formErrors.date != null,
                        errorMessage = uiState.formErrors.date,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                FormSection(title = "Foto Prestasi") {
                    UploadSlot(
                        isUploading = uiState.isUploadingPhoto,
                        fileName = form.photoFileName,
                        uploadedUrl = form.photoUrl,
                        errorMessage = uiState.formErrors.photo,
                        uploadTitle = "Upload Foto",
                        uploadSubtitle = "Format PNG, JPG (Maks. 5MB)",
                        onPick = onPickPhoto,
                        onRemove = actions.onRemovePhoto
                    )
                }

                FormSection(title = "Sertifikat / Lampiran") {
                    UploadSlot(
                        isUploading = uiState.isUploadingAttachment,
                        fileName = form.attachmentFileName,
                        uploadedUrl = form.attachmentUrl,
                        errorMessage = uiState.formErrors.attachment,
                        uploadTitle = "Upload Dokumen",
                        uploadSubtitle = "Format PDF, PNG, JPG (Maks. 5MB)",
                        onPick = onPickAttachment,
                        onRemove = actions.onRemoveAttachment
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                ButtonCustom(
                    text = if (uiState.isSubmitting) "Mengirim..." else "Kirim Pengajuan",
                    onClick = actions.onSubmit,
                    enabled = !uiState.isSubmitting && !uiState.isUploadingPhoto && !uiState.isUploadingAttachment,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(24.dp))
            }

            LoadingOverlay(
                isLoading = uiState.isSubmitting,
                message = "Sedang mengirim..."
            )
        }
    }
}

@Composable
private fun UploadSlot(
    isUploading: Boolean,
    fileName: String,
    uploadedUrl: String?,
    errorMessage: String?,
    uploadTitle: String,
    uploadSubtitle: String,
    onPick: () -> Unit,
    onRemove: () -> Unit
) {
    when {
        isUploading -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Sedang mengunggah...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimaryLight
                )
            }
        }
        !uploadedUrl.isNullOrBlank() && fileName.isNotEmpty() -> {
            TextInputField(
                label = "File Terunggah",
                value = fileName,
                onValueChange = {},
                readOnly = true,
                trailingIcon = {
                    IconButton(onClick = onRemove) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close_24),
                            contentDescription = "Hapus",
                            tint = TextPrimaryLight
                        )
                    }
                }
            )
        }
        else -> {
            FileUpload(
                title = uploadTitle,
                subtitle = uploadSubtitle,
                onClick = onPick,
                isError = errorMessage != null,
                errorMessage = errorMessage
            )
        }
    }
}

@Composable
private fun FormSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
            .background(BackgroundPaperLight)
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = CustomFontFamily,
            color = Primary,
            modifier = Modifier.padding(
                horizontal = Dimens.SECTION_HEADER_PADDING,
                vertical = 12.dp
            )
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = Dimens.SECTION_HEADER_PADDING),
            color = DividerLight
        )
        Column(modifier = Modifier.padding(Dimens.SECTION_HEADER_PADDING)) {
            content()
        }
    }
}

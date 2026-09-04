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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.TextButton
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
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.components.FileUpload
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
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
                        if (uiState.mode.isEdit) "Ubah Prestasi" else "Ajukan Prestasi",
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
            // An edit that could not read its record has nothing to correct, so the refusal
            // replaces the form rather than sitting over an empty one the user could still submit.
            val loadError = uiState.loadError
            if (loadError != null) {
                Text(
                    text = loadError,
                    fontFamily = CustomFontFamily,
                    fontSize = 14.sp,
                    color = TextSecondaryLight,
                    modifier = Modifier
                        .align(Alignment.Center)
                        // Wrap-content text the Box already centres, so the plain cap is enough.
                        .widthIn(max = Dimens.MAX_CONTENT_WIDTH)
                        .padding(Dimens.CONTENT_HORIZONTAL_PADDING)
                )
                return@Scaffold
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(
                        horizontal = Dimens.CONTENT_HORIZONTAL_PADDING,
                        vertical = Dimens.HEADER_SPACING
                    )
                    // The whole form is bounded once, not field by field. Every input here is the
                    // feature's own copy rather than the design system's, so nothing below carries
                    // a cap of its own; the exception is the shared FileUpload, whose inner cap
                    // this deliberately turns into a no-op so the section cards do not end up
                    // stretched to the screen with a 640dp field floating inside them.
                    .contentWidth(),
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

                FormSection(
                    title = if (uiState.isPhotoRequired) "Foto Prestasi *" else "Foto Prestasi"
                ) {
                    UploadSlot(
                        isUploading = uiState.isUploadingPhoto,
                        fileName = form.photoFileName,
                        uploadedUrl = form.photoUrl,
                        errorMessage = uiState.formErrors.photo,
                        uploadTitle = "Upload Foto",
                        uploadSubtitle = "Format PNG, JPG (Maks. 5MB)",
                        onPick = onPickPhoto,
                        // Absent while editing: the photo of a filed achievement may be swapped but
                        // never taken away, so there is no control to press (CR-727). Replacing it
                        // goes through "Ganti", below.
                        onRemove = actions.onRemovePhoto.takeIf { uiState.canClearPhoto },
                        replaceLabel = "Ganti Foto"
                    )
                }

                FormSection(title = "Sertifikat / Lampiran") {
                    Text(
                        text = "Opsional. Kosongkan bila prestasi ini tidak bersertifikat.",
                        fontFamily = CustomFontFamily,
                        fontSize = 12.sp,
                        color = TextSecondaryLight
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    UploadSlot(
                        isUploading = uiState.isUploadingAttachment,
                        fileName = form.attachmentFileName,
                        uploadedUrl = form.attachmentUrl,
                        errorMessage = uiState.formErrors.attachment,
                        uploadTitle = "Upload Dokumen",
                        uploadSubtitle = "Format PDF, PNG, JPG (Maks. 5MB)",
                        onPick = onPickAttachment,
                        // The certificate is evidence: a participant may attach or replace one, but
                        // only a verifier may wipe one the record already holds (`E-120006`).
                        onRemove = actions.onRemoveAttachment.takeIf { uiState.canClearAttachment },
                        replaceLabel = "Ganti Berkas"
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                ButtonCustom(
                    text = when {
                        uiState.isSubmitting -> "Mengirim..."
                        uiState.mode.isEdit -> "Simpan Perubahan"
                        else -> "Kirim Pengajuan"
                    },
                    onClick = actions.onSubmit,
                    // Blocked until a photo is attached while creating, so a submission that the
                    // server would refuse for a missing photo never leaves the device (CR-727).
                    enabled = !uiState.isSubmitting &&
                        !uiState.isUploadingPhoto &&
                        !uiState.isUploadingAttachment &&
                        !uiState.isLoadingRecord &&
                        (!uiState.isPhotoRequired || form.hasPhoto),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(24.dp))
            }

            LoadingOverlay(
                isLoading = uiState.isSubmitting || uiState.isLoadingRecord,
                message = if (uiState.isLoadingRecord) "Memuat prestasi..." else "Sedang mengirim..."
            )
        }
    }
}

/**
 * One file field, in whichever of its three states applies: uploading, holding a file, or empty.
 *
 * [onRemove] is nullable because "may this file be taken away?" is a permission question this
 * screen answers differently per field and per mode (CR-727) — a null hides the clear control while
 * leaving [onPick] available, so a file that cannot be removed can still be replaced.
 */
@Composable
private fun UploadSlot(
    isUploading: Boolean,
    fileName: String,
    uploadedUrl: String?,
    errorMessage: String?,
    uploadTitle: String,
    uploadSubtitle: String,
    onPick: () -> Unit,
    onRemove: (() -> Unit)?,
    replaceLabel: String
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
            Column {
                TextInputField(
                    label = "File Terunggah",
                    value = fileName,
                    onValueChange = {},
                    readOnly = true,
                    trailingIcon = onRemove?.let { remove ->
                        {
                            IconButton(onClick = remove) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_close_24),
                                    contentDescription = "Hapus",
                                    tint = TextPrimaryLight
                                )
                            }
                        }
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // The only way back to the picker once a file is held. It matters most where the
                // clear control is deliberately absent, which would otherwise leave the field
                // frozen on the file it already has.
                TextButton(onClick = onPick) {
                    Text(
                        text = replaceLabel,
                        fontFamily = CustomFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Primary
                    )
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    color = Error,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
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

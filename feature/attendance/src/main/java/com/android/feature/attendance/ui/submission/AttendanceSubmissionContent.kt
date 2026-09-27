package com.android.feature.attendance.ui.submission

import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.android.core.designsystem.components.DatePickerField
import com.android.core.designsystem.components.TextInputField
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.WhiteNeutral
import com.android.feature.attendance.R
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.ui.components.ButtonCustom
import com.android.feature.attendance.ui.components.ConfigErrorCard
import com.android.feature.attendance.ui.components.TopBarGeneral
import com.android.feature.attendance.ui.components.permission.rememberCameraPermissionRequester
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Stateless. The form to file Izin, Sakit, Dinas Luar or Cuti, and the reader's own upcoming filings
 * with a way to cancel each (KB SG-A-12 rules 26 to 30, 77, 80, 89). Functional only — SG-127 builds
 * the "Tidak Bisa Hadir" sheet to its Figma frames.
 */
@Composable
fun AttendanceSubmissionContent(
    uiState: AttendanceSubmissionUiState,
    onNavigateBack: () -> Unit,
    onRetry: () -> Unit,
    onSelectStatus: (AttendanceOutcome) -> Unit,
    onFromDateChanged: (String) -> Unit,
    onToDateChanged: (String) -> Unit,
    onNoteChanged: (String) -> Unit,
    onEvidenceSelected: (Uri, ByteArray) -> Unit,
    onRemoveEvidence: () -> Unit,
    onSubmit: () -> Unit,
    onRequestCancel: (String) -> Unit,
    onConfirmCancel: () -> Unit,
    onDismissCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Saveable: the activity may be recreated while the camera app is in front, and the capture
    // lands at this Uri either way.
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    // Off the main thread: a picked photo may be a cloud item the provider downloads while it is read.
    fun deliver(uri: Uri) {
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }
                    .onFailure { Log.w("AttendanceSubmission", "Could not read the evidence photo", it) }
                    .getOrNull()
            }
            if (bytes != null) onEvidenceSelected(uri, bytes)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val uri = cameraUri
        if (taken && uri != null) deliver(uri)
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) deliver(uri)
    }
    val requestCamera = rememberCameraPermissionRequester(
        onPermissionGranted = {
            val file = File.createTempFile("attendance_evidence_", ".jpg", context.cacheDir)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraUri = uri
            cameraLauncher.launch(uri)
        }
    )

    Scaffold(
        topBar = { TopBarGeneral(title = "Tidak Bisa Hadir", onBackClick = onNavigateBack) },
        containerColor = BackgroundDefaultLight
    ) { padding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                uiState.isLoading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Primary
                )

                uiState.loadError != null -> Column(modifier = Modifier.padding(20.dp)) {
                    ConfigErrorCard(message = uiState.loadError, onRetry = onRetry)
                }

                else -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(top = 12.dp, bottom = 24.dp)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    if (uiState.statuses.isEmpty()) {
                        SectionCard {
                            BodyText("Tidak ada jenis pengajuan yang bisa kamu isi sendiri. Hubungi admin sekolah.")
                        }
                    } else {
                        SubmissionForm(
                            uiState = uiState,
                            onSelectStatus = onSelectStatus,
                            onFromDateChanged = onFromDateChanged,
                            onToDateChanged = onToDateChanged,
                            onNoteChanged = onNoteChanged,
                            onTakePhoto = requestCamera,
                            onPickPhoto = {
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onRemoveEvidence = onRemoveEvidence,
                            onSubmit = onSubmit
                        )
                    }

                    UpcomingSubmissions(uiState = uiState, onRequestCancel = onRequestCancel)
                }
            }
        }
    }

    uiState.pendingCancelDate?.let { date ->
        AlertDialog(
            onDismissRequest = onDismissCancel,
            title = { Text("Batalkan pengajuan?", fontFamily = CustomFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Pengajuan untuk ${AttendanceSubmissionViewModel.displayDate(date)} akan dihapus dan " +
                        "hari itu kembali kosong.",
                    fontFamily = CustomFontFamily
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmCancel) {
                    Text("Batalkan pengajuan", fontFamily = CustomFontFamily, color = Error)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCancel) {
                    Text("Kembali", fontFamily = CustomFontFamily, color = Primary)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubmissionForm(
    uiState: AttendanceSubmissionUiState,
    onSelectStatus: (AttendanceOutcome) -> Unit,
    onFromDateChanged: (String) -> Unit,
    onToDateChanged: (String) -> Unit,
    onNoteChanged: (String) -> Unit,
    onTakePhoto: () -> Unit,
    onPickPhoto: () -> Unit,
    onRemoveEvidence: () -> Unit,
    onSubmit: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Ajukan")
        SectionCard {
            Label("Jenis")
            // Exactly the server's list: a student never sees Dinas Luar or Cuti here, because
            // `/me/config` never offers them one (KB SG-A-12 rules 28 and 30).
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                uiState.statuses.forEach { option ->
                    FilterChip(
                        selected = uiState.selectedStatus == option.status,
                        onClick = { onSelectStatus(option.status) },
                        label = { Text(option.label, fontFamily = CustomFontFamily) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Primary.copy(alpha = 0.14f),
                            selectedLabelColor = Primary
                        )
                    )
                }
            }

            val selected = uiState.selected
            if (selected != null) {
                Spacer(Modifier.height(12.dp))
                DatePickerField(
                    label = if (selected.allowsRange) "Tanggal mulai" else "Tanggal",
                    value = uiState.fromDate,
                    onDateSelected = onFromDateChanged,
                    minDate = uiState.today,
                    isError = uiState.dateError != null && !selected.allowsRange,
                    errorMessage = uiState.dateError.takeIf { !selected.allowsRange }
                )
                if (selected.allowsRange) {
                    Spacer(Modifier.height(10.dp))
                    DatePickerField(
                        label = "Tanggal akhir",
                        value = uiState.toDate,
                        onDateSelected = onToDateChanged,
                        minDate = uiState.fromDate.ifBlank { uiState.today },
                        isError = uiState.dateError != null,
                        errorMessage = uiState.dateError
                    )
                }
                Spacer(Modifier.height(6.dp))
                HintText(
                    if (selected.allowsRange) {
                        "Hari tanpa jadwal presensi di rentang ini dilewati otomatis."
                    } else {
                        "Izin diajukan per hari."
                    }
                )

                Spacer(Modifier.height(14.dp))
                Label(if (selected.requiresEvidence) "Foto bukti (wajib)" else "Foto bukti (opsional)")
                EvidencePicker(
                    uiState = uiState,
                    onTakePhoto = onTakePhoto,
                    onPickPhoto = onPickPhoto,
                    onRemove = onRemoveEvidence
                )
                uiState.evidenceError?.let { ErrorText(it) }

                Spacer(Modifier.height(14.dp))
                TextInputField(
                    value = uiState.note,
                    onValueChange = onNoteChanged,
                    label = "Keterangan (opsional)",
                    placeholder = "Contoh: demam, surat dokter terlampir",
                    singleLine = false,
                    minLines = 3,
                    helperText = "${uiState.note.length}/300"
                )

                Spacer(Modifier.height(16.dp))
                ButtonCustom(
                    text = if (uiState.isSubmitting) "Mengirim…" else "Kirim ${selected.label}",
                    onClick = onSubmit,
                    enabled = uiState.canSubmit,
                    isFullWidth = true,
                    backgroundColor = Primary,
                    textColor = WhiteNeutral,
                    icon = if (uiState.isSubmitting) {
                        {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = WhiteNeutral,
                                strokeWidth = 2.dp
                            )
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.height(50.dp)
                )
                Spacer(Modifier.height(6.dp))
                HintText("Pengajuan langsung berlaku tanpa persetujuan, dan admin bisa mengubahnya bila tidak sah.")
            }
        }
    }
}

@Composable
private fun EvidencePicker(
    uiState: AttendanceSubmissionUiState,
    onTakePhoto: () -> Unit,
    onPickPhoto: () -> Unit,
    onRemove: () -> Unit
) {
    val uri = uiState.evidenceUri
    when {
        uiState.isPreparingEvidence -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Primary, strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            HintText("Menyiapkan foto…")
        }

        uri != null -> Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = uri,
                contentDescription = "Foto bukti",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(Modifier.width(12.dp))
            TextButton(onClick = onRemove) {
                Text("Hapus foto", fontFamily = CustomFontFamily, color = Error)
            }
        }

        else -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onTakePhoto, modifier = Modifier.weight(1f)) {
                Icon(
                    painter = painterResource(R.drawable.ic_camera_24),
                    contentDescription = null,
                    tint = Primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Kamera", fontFamily = CustomFontFamily, color = Primary)
            }
            OutlinedButton(onClick = onPickPhoto, modifier = Modifier.weight(1f)) {
                Icon(
                    painter = painterResource(R.drawable.ic_description_24),
                    contentDescription = null,
                    tint = Primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Galeri", fontFamily = CustomFontFamily, color = Primary)
            }
        }
    }
}

@Composable
private fun UpcomingSubmissions(
    uiState: AttendanceSubmissionUiState,
    onRequestCancel: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Pengajuan saya")
        SectionCard {
            when {
                uiState.isLoadingUpcoming && uiState.upcoming.isEmpty() ->
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Primary, strokeWidth = 2.dp)

                uiState.upcomingError != null && uiState.upcoming.isEmpty() ->
                    BodyText("Daftar pengajuan tidak bisa dimuat: ${uiState.upcomingError}")

                uiState.upcoming.isEmpty() ->
                    BodyText("Belum ada pengajuan untuk hari ini dan ke depan.")

                else -> uiState.upcoming.forEachIndexed { index, record ->
                    if (index > 0) HorizontalDivider(color = DividerLight, thickness = 0.6.dp)
                    UpcomingRow(
                        record = record,
                        isCancelling = uiState.cancellingDate == record.date,
                        canCancel = uiState.cancellingDate == null,
                        onCancel = { onRequestCancel(record.date) }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            HintText("Pengajuan bisa dibatalkan selama tanggalnya belum lewat. Setelah itu hanya admin yang bisa mengubahnya.")
        }
    }
}

@Composable
private fun UpcomingRow(
    record: AttendanceRecord,
    isCancelling: Boolean,
    canCancel: Boolean,
    onCancel: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = record.outcome.label,
                fontFamily = CustomFontFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight
            )
            Text(
                text = AttendanceSubmissionViewModel.displayDate(record.date),
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondaryLight
            )
            record.note?.takeIf { it.isNotBlank() }?.let { HintText(it) }
        }
        if (isCancelling) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Error, strokeWidth = 2.dp)
        } else {
            TextButton(onClick = onCancel, enabled = canCancel) {
                Text("Batalkan", fontFamily = CustomFontFamily, color = if (canCancel) Error else TextSecondaryLight)
            }
        }
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BackgroundPaperLight)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        content()
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        fontFamily = CustomFontFamily,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        color = TextSecondaryLight,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun Label(text: String) {
    Text(
        text = text,
        fontFamily = CustomFontFamily,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextPrimaryLight,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun BodyText(text: String) {
    Text(
        text = text,
        fontFamily = CustomFontFamily,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Medium,
        color = TextSecondaryLight,
        lineHeight = 18.sp
    )
}

@Composable
private fun HintText(text: String) {
    Text(
        text = text,
        fontFamily = CustomFontFamily,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = TextSecondaryLight,
        lineHeight = 15.sp
    )
}

@Composable
private fun ErrorText(text: String) {
    Text(
        text = text,
        fontFamily = CustomFontFamily,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        color = Error,
        modifier = Modifier.padding(top = 6.dp)
    )
}

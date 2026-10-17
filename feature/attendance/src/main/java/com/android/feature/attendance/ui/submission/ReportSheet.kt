package com.android.feature.attendance.ui.submission

import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.components.DatePickerField
import com.android.core.designsystem.components.DropdownField
import com.android.core.designsystem.components.DropdownOption
import com.android.core.designsystem.components.TextInputField
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.BlackNeutral
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.WhiteNeutral
import com.android.feature.attendance.R
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.ui.components.SheetDragHandle
import com.android.feature.attendance.ui.components.THUMBNAIL_SIZE
import com.android.feature.attendance.ui.components.permission.rememberCameraPermissionRequester
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Figma "Report sheet": filing Izin, Sakit, Dinas Luar or Cuti from the Presensi screen, over it,
 * with a second sheet for where the attachment comes from (Figma "Report sheet (photo source)").
 *
 * @param message a failure the ViewModel reported while the sheet is open. A toast would land
 *   under the sheet's window, where nobody sees it, so it is said here instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReportSheet(
    uiState: AttendanceSubmissionUiState,
    message: String?,
    onSelectStatus: (AttendanceOutcome) -> Unit,
    onFromDateChanged: (String) -> Unit,
    onToDateChanged: (String) -> Unit,
    onNoteChanged: (String) -> Unit,
    onEvidenceSelected: (Uri, ByteArray, String?) -> Unit,
    onRemoveEvidence: () -> Unit,
    onSubmit: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showSource by rememberSaveable { mutableStateOf(false) }
    // Saveable: the activity may be recreated while the camera app is in front.
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    // Off the main thread: a picked photo may be a cloud item the provider downloads while it is read.
    fun deliver(uri: Uri) {
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }
                    .onFailure { Log.w("ReportSheet", "Could not read the attachment", it) }
                    .getOrNull()
            }
            if (bytes != null) onEvidenceSelected(uri, bytes, context.contentResolver.getType(uri))
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val uri = cameraUri
        if (taken && uri != null) deliver(uri)
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) deliver(uri)
    }
    // An image or a PDF from the file manager, as iOS takes either: an image is re-encoded as a
    // JPEG, a PDF goes as it is.
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = BorderRadius.xxl, topEnd = BorderRadius.xxl),
        containerColor = BackgroundPaperLight,
        dragHandle = { SheetDragHandle() }
    ) {
        ReportSheetContent(
            uiState = uiState,
            message = message,
            onSelectStatus = onSelectStatus,
            onFromDateChanged = onFromDateChanged,
            onToDateChanged = onToDateChanged,
            onNoteChanged = onNoteChanged,
            onPickAttachment = { showSource = true },
            onRemoveAttachment = onRemoveEvidence,
            onSubmit = onSubmit,
            onRetry = onRetry,
            onCancel = onDismiss
        )
    }

    if (showSource) {
        ModalBottomSheet(
            onDismissRequest = { showSource = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = BorderRadius.xxl, topEnd = BorderRadius.xxl),
            containerColor = BackgroundPaperLight,
            dragHandle = { SheetDragHandle() }
        ) {
            PhotoSourceContent(
                onCamera = {
                    showSource = false
                    requestCamera()
                },
                onGallery = {
                    showSource = false
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onFile = {
                    showSource = false
                    fileLauncher.launch(arrayOf("image/*", AttendanceSubmissionViewModel.PDF_MIME_TYPE))
                }
            )
        }
    }
}

/** The form itself, stateless. */
@Composable
internal fun ReportSheetContent(
    uiState: AttendanceSubmissionUiState,
    message: String?,
    onSelectStatus: (AttendanceOutcome) -> Unit,
    onFromDateChanged: (String) -> Unit,
    onToDateChanged: (String) -> Unit,
    onNoteChanged: (String) -> Unit,
    onPickAttachment: () -> Unit,
    onRemoveAttachment: () -> Unit,
    onSubmit: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Text(text = "Tidak Bisa Hadir", style = MaterialTheme.typography.titleLarge, color = TextPrimaryLight)

        when {
            uiState.isLoading -> Text(text = "Memuat…", style = CustomTypography.rowBody, color = TextSecondaryLight)
            uiState.loadError != null -> {
                Text(text = uiState.loadError, style = CustomTypography.rowBody, color = TextSecondaryLight)
                ButtonCustom(text = "Coba Lagi", onClick = onRetry, isFullWidth = true)
            }
            uiState.statuses.isEmpty() -> Text(
                text = "Tidak ada jenis laporan yang bisa kamu isi sendiri. Hubungi admin sekolah.",
                style = CustomTypography.rowBody,
                color = TextSecondaryLight
            )
            else -> ReportForm(
                uiState = uiState,
                message = message,
                onSelectStatus = onSelectStatus,
                onFromDateChanged = onFromDateChanged,
                onToDateChanged = onToDateChanged,
                onNoteChanged = onNoteChanged,
                onPickAttachment = onPickAttachment,
                onRemoveAttachment = onRemoveAttachment,
                onSubmit = onSubmit,
                onCancel = onCancel
            )
        }
    }
}

@Composable
private fun ReportForm(
    uiState: AttendanceSubmissionUiState,
    message: String?,
    onSelectStatus: (AttendanceOutcome) -> Unit,
    onFromDateChanged: (String) -> Unit,
    onToDateChanged: (String) -> Unit,
    onNoteChanged: (String) -> Unit,
    onPickAttachment: () -> Unit,
    onRemoveAttachment: () -> Unit,
    onSubmit: () -> Unit,
    onCancel: () -> Unit
) {
    DropdownField(
        label = "Status",
        selectedValue = uiState.selectedStatus,
        options = uiState.statuses.map { DropdownOption(it.status, it.label) },
        onValueSelected = onSelectStatus,
        placeholder = "Pilih Status"
    )
    // The one date error belongs to the field it is about: the end of a range, or the single date.
    val dateOnEnd = uiState.allowsRange && uiState.fromDate.isNotBlank()
    DatePickerField(
        label = "Mulai",
        value = uiState.fromDate.asShownDate(),
        onDateSelected = { onFromDateChanged(it.asIsoDate()) },
        isError = uiState.dateError != null && !dateOnEnd,
        errorMessage = uiState.dateError.takeIf { !dateOnEnd },
        dateFormat = SHOWN_DATE_PATTERN,
        minDate = uiState.today?.asShownDate()
    )
    // Izin is filed one day at a time (rule 26): it has no end to pick.
    if (uiState.allowsRange) {
        DatePickerField(
            label = "Sampai",
            value = uiState.toDate.asShownDate(),
            onDateSelected = { onToDateChanged(it.asIsoDate()) },
            isError = uiState.dateError != null && dateOnEnd,
            errorMessage = uiState.dateError.takeIf { dateOnEnd },
            dateFormat = SHOWN_DATE_PATTERN,
            minDate = (uiState.fromDate.ifBlank { uiState.today })?.asShownDate()
        )
    }
    TextInputField(
        value = uiState.note,
        onValueChange = onNoteChanged,
        label = "Catatan",
        singleLine = false,
        maxLines = 4
    )
    // "Kirim" stays off while a required attachment is missing, so the reason is said as soon as it
    // is the one thing left (Figma "Report sheet (validation)"), not after a tap that cannot happen.
    val evidenceMessage = uiState.evidenceError
        ?: uiState.selected
            ?.takeIf { it.requiresEvidence && !uiState.hasEvidence && uiState.fromDate.isNotBlank() }
            ?.let { "Lampiran wajib untuk ${it.label}." }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        val photo = uiState.evidenceUri
        if (photo != null) {
            AttachmentPreview(
                photo = photo,
                isPdf = uiState.isEvidencePdf,
                isBusy = uiState.isPreparingEvidence,
                onReplace = onPickAttachment,
                onRemove = onRemoveAttachment
            )
        } else {
            Dropzone(
                isError = evidenceMessage != null,
                isBusy = uiState.isPreparingEvidence,
                onClick = onPickAttachment
            )
        }
        evidenceMessage?.let { ErrorHelper(it) }
    }
    message?.let { ErrorHelper(it) }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        ButtonCustom(
            text = "Batal",
            onClick = onCancel,
            modifier = Modifier.weight(1f),
            backgroundColor = BackgroundPaperLight,
            textColor = Primary,
            borderColor = Primary
        )
        ButtonCustom(
            text = "Kirim",
            onClick = onSubmit,
            modifier = Modifier.weight(1f),
            enabled = uiState.canSubmit
        )
    }
}

@Composable
private fun ErrorHelper(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = Spacing.md),
        style = CustomTypography.rowCaption,
        color = Error
    )
}

/** Figma "Dropzone": a dashed, tappable box — red when the attachment is required and missing. */
@Composable
private fun Dropzone(isError: Boolean, isBusy: Boolean, onClick: () -> Unit) {
    val stroke = if (isError) Error else Primary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BorderRadius.lg))
            .drawWithContent {
                drawContent()
                val width = 1.5.dp.toPx()
                drawRoundRect(
                    color = stroke,
                    topLeft = androidx.compose.ui.geometry.Offset(width / 2, width / 2),
                    size = androidx.compose.ui.geometry.Size(size.width - width, size.height - width),
                    cornerRadius = CornerRadius(BorderRadius.lg.toPx()),
                    style = Stroke(width = width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
                )
            }
            .clickable(enabled = !isBusy, role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_ph_image_square),
            contentDescription = null,
            tint = Primary,
            modifier = Modifier.size(THUMBNAIL_SIZE)
        )
        Text(
            text = "Pilih Lampiran",
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimaryLight,
            textAlign = TextAlign.Center
        )
        Text(
            text = if (isBusy) "Menyiapkan lampiran…" else "Ketuk untuk memilih gambar atau dokumen",
            style = CustomTypography.rowCaption,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Figma "Attachment preview": the chosen photo in the dropzone's place, at the dropzone's height so
 * the sheet does not jump, with a trash button over its corner. Tapping the photo picks another. A
 * PDF has no picture to show, so it stands as its glyph.
 */
@Composable
private fun AttachmentPreview(photo: Uri, isPdf: Boolean, isBusy: Boolean, onReplace: () -> Unit, onRemove: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ATTACHMENT_PREVIEW_HEIGHT)
            .clip(RoundedCornerShape(BorderRadius.lg))
            .background(BackgroundBodySolid)
    ) {
        val replace = Modifier
            .fillMaxSize()
            .clickable(enabled = !isBusy, onClickLabel = "Ganti lampiran", role = Role.Button, onClick = onReplace)
        if (isPdf) {
            Column(
                modifier = replace.semantics { contentDescription = "Lampiran PDF terpilih" },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterVertically)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_ph_file_pdf),
                    contentDescription = null,
                    tint = Primary,
                    modifier = Modifier.size(THUMBNAIL_SIZE)
                )
                Text(text = "Dokumen PDF", style = CustomTypography.rowCaption, color = TextSecondaryLight)
            }
        } else {
            AsyncImage(
                model = photo,
                contentDescription = "Lampiran terpilih",
                contentScale = ContentScale.Crop,
                modifier = replace
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(Spacing.xxs)
                .size(Spacing.xxxxl)
                .clip(CircleShape)
                .clickable(enabled = !isBusy, role = Role.Button, onClick = onRemove)
                .semantics { contentDescription = "Hapus lampiran" },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(REMOVE_DISC_SIZE)
                    .clip(CircleShape)
                    .background(BlackNeutral.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_ph_trash),
                    contentDescription = null,
                    tint = WhiteNeutral,
                    modifier = Modifier.size(REMOVE_ICON_SIZE)
                )
            }
        }
    }
}

private val ATTACHMENT_PREVIEW_HEIGHT = 159.dp
private val REMOVE_DISC_SIZE = 36.dp
private val REMOVE_ICON_SIZE = 20.dp

/** Figma "Report sheet (photo source)". */
@Composable
internal fun PhotoSourceContent(onCamera: () -> Unit, onGallery: () -> Unit, onFile: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = Spacing.xs, end = Spacing.xs, bottom = Spacing.xl)
    ) {
        Text(
            text = "Pilih Lampiran",
            modifier = Modifier.padding(horizontal = Spacing.sm),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimaryLight
        )
        SourceItem(R.drawable.ic_ph_camera, "Ambil Foto", onCamera)
        SourceItem(R.drawable.ic_ph_images, "Pilih dari Galeri", onGallery)
        SourceItem(R.drawable.ic_ph_file_text, "Pilih dari File", onFile)
    }
}

@Composable
private fun SourceItem(icon: Int, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Spacing.xxxxl)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painter = painterResource(icon), contentDescription = null, tint = TextSecondaryLight)
        Box(modifier = Modifier.weight(1f)) {
            Text(text = label, style = CustomTypography.rowBody, color = TextPrimaryLight)
        }
    }
}

/**
 * The design writes a date "18 Sep 2026"; the form keeps it as `yyyy-MM-dd`. Converted with the
 * same SimpleDateFormat, locale and UTC zone [DatePickerField] formats its pick with, so a round trip
 * lands on the same day in every locale.
 */
private const val SHOWN_DATE_PATTERN = "d MMM yyyy"

private fun dateFormat(pattern: String) = SimpleDateFormat(pattern, Locale.getDefault()).apply {
    timeZone = TimeZone.getTimeZone("UTC")
}

private fun String.asShownDate(): String = runCatching {
    dateFormat(SHOWN_DATE_PATTERN).format(dateFormat(ISO_DATE_PATTERN).parse(this)!!)
}.getOrDefault("")

private fun String.asIsoDate(): String = runCatching {
    dateFormat(ISO_DATE_PATTERN).format(dateFormat(SHOWN_DATE_PATTERN).parse(this)!!)
}.getOrDefault(this)

private const val ISO_DATE_PATTERN = "yyyy-MM-dd"

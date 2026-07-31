package com.android.feature.lms.ui.assignmentdetail

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.android.core.designsystem.components.FileUpload
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Warning
import com.android.feature.lms.domain.model.AssignmentDetail
import com.android.feature.lms.domain.model.LmsAttachment
import com.android.feature.lms.domain.model.MaterialType
import com.android.feature.lms.domain.model.SubmissionFileType
import com.android.feature.lms.domain.model.SubmissionStatus
import com.android.feature.lms.ui.components.HtmlText
import com.android.feature.lms.ui.components.LmsCard
import com.android.feature.lms.ui.components.LmsColors
import com.android.feature.lms.ui.components.LmsErrorState
import com.android.feature.lms.ui.components.PdfViewer
import com.android.feature.lms.ui.components.SectionContainer
import com.android.feature.lms.ui.components.SubmissionStatusChip
import com.android.feature.lms.ui.components.formatDate
import com.android.feature.lms.ui.components.formatGrade
import com.android.feature.lms.ui.components.visual
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignmentDetailContent(
    uiState: AssignmentDetailUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onPickFile: (ByteArray, String, String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pdfUrl by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            scope.launch(Dispatchers.IO) {
                val resolver = context.contentResolver
                val mime = SubmissionFileType.normalize(resolver.getType(it) ?: "application/octet-stream")
                var name = "jawaban"
                resolver.query(it, null, null, null, null)?.use { cursor ->
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && cursor.moveToFirst()) name = cursor.getString(idx) ?: name
                }
                val bytes = resolver.openInputStream(it)?.use { input -> input.readBytes() }
                if (bytes != null) onPickFile(bytes, name, mime)
            }
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(text = uiState.assignment?.title?.ifBlank { "Tugas" } ?: "Tugas", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                uiState.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                uiState.assignment == null ->
                    LmsErrorState(
                        message = uiState.error ?: "Tugas tidak ditemukan",
                        onRetry = onRefresh,
                        modifier = Modifier.fillMaxSize(),
                    )

                else -> AssignmentBody(
                    assignment = uiState.assignment,
                    pickedFileName = uiState.pickedFileName,
                    isSubmitting = uiState.isSubmitting,
                    onPick = { picker.launch(SubmissionFileType.ALLOWED.toTypedArray()) },
                    onSubmit = onSubmit,
                    onOpenAttachment = { pdfUrl = it },
                )
            }
        }
    }

    pdfUrl?.let { url ->
        Dialog(
            onDismissRequest = { pdfUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.surface,
                topBar = {
                    TopAppBar(
                        title = { Text("Lampiran") },
                        navigationIcon = {
                            IconButton(onClick = { pdfUrl = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "Tutup")
                            }
                        },
                    )
                },
            ) { p ->
                Box(Modifier.fillMaxSize().padding(p)) { PdfViewer(url = url) }
            }
        }
    }
}

@Composable
private fun AssignmentBody(
    assignment: AssignmentDetail,
    pickedFileName: String?,
    isSubmitting: Boolean,
    onPick: () -> Unit,
    onSubmit: () -> Unit,
    onOpenAttachment: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AssignmentHeaderCard(
            title = assignment.title,
            dueDate = assignment.dueDate,
            points = assignment.points,
            status = assignment.submission?.status ?: SubmissionStatus.NOT_SUBMITTED,
        )

        if (assignment.instructionsHtml.isNotBlank()) {
            SectionContainer(title = "Instruksi") {
                HtmlText(html = assignment.instructionsHtml, modifier = Modifier.fillMaxWidth())
            }
        }

        if (assignment.attachments.isNotEmpty()) {
            SectionContainer(title = "Lampiran Soal") {
                assignment.attachments.forEachIndexed { index, attachment ->
                    if (index > 0) Spacer(Modifier.height(8.dp))
                    AttachmentItem(attachment = attachment, onClick = { onOpenAttachment(attachment.url) })
                }
            }
        }

        if (assignment.instructionsHtml.isBlank() && assignment.attachments.isEmpty()) {
            EmptyAssignmentNote()
        }

        SectionContainer(title = "Pekerjaan Saya") {
            val submission = assignment.submission
            val status = submission?.status ?: SubmissionStatus.NOT_SUBMITTED
            Row(verticalAlignment = Alignment.CenterVertically) {
                SubmissionStatusChip(status = status)
                submission?.grade?.let {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Nilai: ${formatGrade(it)}" + (assignment.points?.let { max -> " / $max" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LmsColors.Success,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            submission?.submittedAt?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Dikumpulkan pada ${formatDate(it)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            submission?.feedback?.let { feedback ->
                Spacer(Modifier.height(12.dp))
                TeacherFeedback(feedback = feedback)
            }

            val myFiles = submission?.attachments.orEmpty()
            if (myFiles.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Berkas yang dikumpulkan",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                myFiles.forEach { attachment ->
                    Spacer(Modifier.height(8.dp))
                    AttachmentItem(attachment = attachment, onClick = { onOpenAttachment(attachment.url) })
                }
            }

            // The backend only accepts attachments (and a submit) while the submission is DRAFT or
            // RETURNED — showing the form for a SUBMITTED/LATE/GRADED one would only earn a 400.
            if (status.isEditable) {
                Spacer(Modifier.height(16.dp))
                FileUpload(
                    title = pickedFileName ?: "Unggah Jawaban",
                    subtitle = "Format PDF, gambar, atau dokumen (maks. 5MB)",
                    onClick = onPick,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onSubmit,
                    enabled = pickedFileName != null && !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (status == SubmissionStatus.RETURNED) "Kumpulkan Ulang" else "Kumpulkan",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Tugas ini sudah dikumpulkan. Hubungi guru jika ingin merevisi jawaban.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

/**
 * Identity header for a Tugas: an accent icon tile, an eyebrow label, the title, an urgency-tinted
 * due date + points meta row, and a status pill — mirrors `MaterialHeaderCard`'s card language so
 * the two detail screens read as one family (Tugas was previously left in a flatter, older style).
 */
@Composable
private fun AssignmentHeaderCard(
    title: String,
    dueDate: String?,
    points: Int?,
    status: SubmissionStatus,
) {
    val accent = LmsColors.Info
    LmsCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Assignment,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TUGAS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        color = accent,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = title.ifBlank { "Tugas" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val (deadlineText, deadlineColor, deadlineUrgent) = deadlineMeta(dueDate)
                MetaItem(Icons.Filled.Schedule, deadlineText, deadlineColor, emphasize = deadlineUrgent)
                points?.let { MetaItem(Icons.Filled.Star, "$it poin") }
            }

            Spacer(Modifier.height(16.dp))
            StatusPill(status = status)
        }
    }
}

@Composable
private fun MetaItem(
    icon: ImageVector,
    text: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    emphasize: Boolean = false,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Normal,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatusPill(status: SubmissionStatus) {
    val visual = status.visual()
    val icon = when (status) {
        SubmissionStatus.NOT_SUBMITTED -> Icons.Filled.RadioButtonUnchecked
        SubmissionStatus.DRAFT -> Icons.Filled.EditNote
        SubmissionStatus.SUBMITTED -> Icons.Filled.CheckCircle
        SubmissionStatus.LATE -> Icons.Filled.Schedule
        SubmissionStatus.GRADED -> Icons.Filled.Grade
        SubmissionStatus.RETURNED -> Icons.Filled.Replay
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(visual.color.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = visual.color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = visual.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = visual.color,
        )
    }
}

/** The teacher's note on a graded or returned submission — the student's only reply channel here. */
@Composable
private fun TeacherFeedback(feedback: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = LmsColors.Info.copy(alpha = 0.08f),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "Catatan Guru",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = LmsColors.Info,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = feedback,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private data class DeadlineMeta(val text: String, val color: Color, val urgent: Boolean)

/** Due-date reading: overdue red, today/tomorrow amber, a few days out neutral, then an absolute date. */
@Composable
private fun deadlineMeta(rawDueDate: String?): DeadlineMeta {
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val raw = rawDueDate?.takeIf { it.isNotBlank() } ?: return DeadlineMeta("Tanpa tenggat", neutral, false)
    val due = parseLocalDate(raw) ?: return DeadlineMeta("Tenggat ${formatDate(raw)}", neutral, false)
    val days = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), due)
    return when {
        days < 0 -> DeadlineMeta("Terlambat", Error, true)
        days == 0L -> DeadlineMeta("Tenggat hari ini", Warning, true)
        days == 1L -> DeadlineMeta("Tenggat besok", Warning, true)
        else -> DeadlineMeta("Tenggat ${formatDate(raw)}", neutral, false)
    }
}

private fun parseLocalDate(raw: String): LocalDate? = try {
    LocalDate.parse(raw.substringBefore('T'))
} catch (e: DateTimeParseException) {
    null
}

@Composable
private fun EmptyAssignmentNote() {
    LmsCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Assignment,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Belum ada instruksi untuk tugas ini.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AttachmentItem(attachment: LmsAttachment, onClick: () -> Unit) {
    val accent = LmsColors.Info
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = attachment.type.displayIcon(),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.name.ifBlank { "Lampiran" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = attachment.type.label(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Filled.OpenInNew,
                contentDescription = "Buka",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun MaterialType.displayIcon(): ImageVector = when (this) {
    MaterialType.VIDEO -> Icons.Filled.PlayCircle
    MaterialType.LINK -> Icons.Filled.Link
    MaterialType.TEXT -> Icons.AutoMirrored.Filled.Article
    MaterialType.DOCUMENT, MaterialType.OTHER -> Icons.Filled.Description
}

private fun MaterialType.label(): String = when (this) {
    MaterialType.VIDEO -> "Video"
    MaterialType.LINK -> "Tautan"
    MaterialType.TEXT -> "Teks"
    MaterialType.DOCUMENT -> "Dokumen"
    MaterialType.OTHER -> "Berkas"
}

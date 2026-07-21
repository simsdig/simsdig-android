package com.android.feature.lms.ui.assignmentdetail

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.android.core.designsystem.components.FileUpload
import com.android.feature.lms.domain.model.AssignmentDetail
import com.android.feature.lms.domain.model.LmsAttachment
import com.android.feature.lms.domain.model.SubmissionFileType
import com.android.feature.lms.domain.model.SubmissionStatus
import com.android.feature.lms.ui.components.HtmlText
import com.android.feature.lms.ui.components.LmsColors
import com.android.feature.lms.ui.components.LmsErrorState
import com.android.feature.lms.ui.components.PdfViewer
import com.android.feature.lms.ui.components.SectionContainer
import com.android.feature.lms.ui.components.SubmissionStatusChip
import com.android.feature.lms.ui.components.formatDate
import com.android.feature.lms.ui.components.formatGrade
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
        AssignmentBanner(
            dueDate = assignment.dueDate,
            points = assignment.points,
            status = assignment.submission?.status ?: SubmissionStatus.NOT_SUBMITTED,
        )

        SectionContainer(title = "Instruksi") {
            if (assignment.instructionsHtml.isNotBlank()) {
                HtmlText(html = assignment.instructionsHtml, modifier = Modifier.fillMaxWidth())
            } else {
                Text(
                    text = "Belum ada instruksi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (assignment.attachments.isNotEmpty()) {
            SectionContainer(title = "Lampiran soal") {
                assignment.attachments.forEachIndexed { index, attachment ->
                    if (index > 0) Spacer(Modifier.height(8.dp))
                    AttachmentItem(attachment = attachment, onClick = { onOpenAttachment(attachment.url) })
                }
            }
        }

        SectionContainer(title = "Pekerjaan Saya") {
            val submission = assignment.submission
            Row(verticalAlignment = Alignment.CenterVertically) {
                SubmissionStatusChip(status = submission?.status ?: SubmissionStatus.NOT_SUBMITTED)
                submission?.grade?.let {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Nilai: ${formatGrade(it)}",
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
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text("Kumpulkan")
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun AssignmentBanner(
    dueDate: String?,
    points: Int?,
    status: SubmissionStatus,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = dueDate?.takeIf { it.isNotBlank() }?.let { "Tenggat ${formatDate(it)}" }
                            ?: "Tanpa tenggat",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    points?.let {
                        Text(
                            text = "$it poin",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            SubmissionStatusChip(status = status)
        }
    }
}

@Composable
private fun AttachmentItem(attachment: LmsAttachment, onClick: () -> Unit) {
    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.AttachFile,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = attachment.name.ifBlank { "Lampiran" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

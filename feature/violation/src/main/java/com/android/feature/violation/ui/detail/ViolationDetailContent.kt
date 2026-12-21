package com.android.feature.violation.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.ErrorText
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.violation.R
import com.android.feature.violation.domain.model.ReportedStudent
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.ui.components.ViolationFormat
import com.android.feature.violation.ui.components.ViolationPhotoThumb
import com.android.feature.violation.ui.components.ViolationPhotoUrls
import com.android.feature.violation.ui.components.ViolationStatusChip

class ViolationDetailActions(
    val onNavigateBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onRequestDelete: () -> Unit = {},
    val onDismissDelete: () -> Unit = {},
    val onConfirmDelete: () -> Unit = {},
    val onRequestApprove: () -> Unit = {},
    val onDismissApprove: () -> Unit = {},
    val onConfirmApprove: () -> Unit = {},
    val onRequestReject: () -> Unit = {},
    val onRejectNoteChange: (String) -> Unit = {},
    val onDismissReject: () -> Unit = {},
    val onConfirmReject: () -> Unit = {}
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViolationDetailContent(
    uiState: ViolationDetailUiState,
    photoUrls: ViolationPhotoUrls,
    actions: ViolationDetailActions,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Detail Pelanggaran",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                },
                navigationIcon = {
                    IconButton(onClick = actions.onNavigateBack) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_violation_back),
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight)
            )
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        val report = uiState.report
        when {
            uiState.isLoading -> CenteredBox(Modifier.padding(innerPadding)) { CircularProgressIndicator() }
            uiState.unavailableMessage != null -> MessageWithAction(
                message = uiState.unavailableMessage,
                actionLabel = "Kembali",
                onAction = actions.onNavigateBack,
                modifier = Modifier.padding(innerPadding)
            )
            report == null -> MessageWithAction(
                message = uiState.error ?: "Gagal memuat laporan",
                actionLabel = "Coba lagi",
                onAction = actions.onRetry,
                modifier = Modifier.padding(innerPadding)
            )
            else -> ReportBody(
                uiState = uiState,
                report = report,
                photoUrls = photoUrls,
                actions = actions,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }

    val report = uiState.report
    if (uiState.showApproveDialog && report != null) {
        ApproveDialog(
            report = report,
            isReviewing = uiState.isReviewing,
            onConfirm = actions.onConfirmApprove,
            onDismiss = actions.onDismissApprove
        )
    }

    if (uiState.rejectDialog.isVisible) {
        RejectDialog(
            state = uiState.rejectDialog,
            isReviewing = uiState.isReviewing,
            onNoteChange = actions.onRejectNoteChange,
            onConfirm = actions.onConfirmReject,
            onDismiss = actions.onDismissReject
        )
    }

    if (uiState.showDeleteDialog) {
        DeleteDialog(
            isDeleting = uiState.isDeleting,
            onConfirm = actions.onConfirmDelete,
            onDismiss = actions.onDismissDelete
        )
    }
}

@Composable
private fun ReportBody(
    uiState: ViolationDetailUiState,
    report: ViolationReport,
    photoUrls: ViolationPhotoUrls,
    actions: ViolationDetailActions,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ViolationStatusChip(status = report.status)
            Text(
                text = ViolationFormat.date(report.date),
                fontSize = 13.sp,
                color = TextSecondaryLight,
                fontFamily = CustomFontFamily
            )
        }

        uiState.reviewNote?.let { note ->
            Section(title = "Catatan peninjau") { Body(note) }
        }

        Section(title = "Jenis Pelanggaran") {
            Body("${report.type.name} · ${ViolationFormat.points(report.type.points)}")
        }

        Section(title = "Siswa (${report.students.size})") {
            if (report.students.isEmpty()) {
                Body("Tidak ada siswa")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    report.students.forEach { StudentRow(student = it, showPoints = uiState.showsPoints) }
                }
            }
        }

        Section(title = "Tanggal") { Body(ViolationFormat.date(report.date)) }

        Section(title = "Pelapor") { Body(report.reporterName ?: "-") }

        report.reviewerName?.let { reviewer ->
            Section(title = "Ditinjau oleh") { Body(reviewer) }
        }

        Section(title = "Deskripsi") { Body(report.description?.takeIf { it.isNotBlank() } ?: "-") }

        if (report.photos.isNotEmpty()) {
            Section(title = "Foto Bukti") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    report.photos.forEach { key ->
                        ViolationPhotoThumb(photoKey = key, photoUrls = photoUrls, size = 96.dp, zoomable = true)
                    }
                }
            }
        }

        ActionsArea(uiState = uiState, actions = actions)
    }
}

@Composable
private fun ActionsArea(uiState: ViolationDetailUiState, actions: ViolationDetailActions) {
    if (uiState.canReview) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = actions.onRequestReject,
                enabled = !uiState.isActing,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Error.copy(alpha = if (uiState.isActing) 0.4f else 1f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Error)
            ) {
                Text(text = "Tolak", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = actions.onRequestApprove,
                enabled = !uiState.isActing,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text(text = "Setujui", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (uiState.canDelete) {
        OutlinedButton(
            onClick = actions.onRequestDelete,
            enabled = !uiState.isActing,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Error)
        ) {
            Text(text = "Hapus Laporan", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun StudentRow(student: ReportedStudent, showPoints: Boolean) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = student.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                fontFamily = CustomFontFamily,
                modifier = Modifier.weight(1f)
            )
            val points = student.points
            if (showPoints && points != null) {
                Text(
                    text = ViolationFormat.points(points),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = ErrorText,
                    fontFamily = CustomFontFamily
                )
            }
        }
        Text(
            text = listOfNotNull("NISN ${student.nisn}", student.className).joinToString(" · "),
            fontSize = 12.sp,
            color = TextSecondaryLight,
            fontFamily = CustomFontFamily
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = BackgroundPaperLight,
        shadowElevation = 1.dp,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondaryLight,
                fontFamily = CustomFontFamily
            )
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
private fun Body(text: String) {
    Text(text = text, fontSize = 15.sp, color = TextPrimaryLight, fontFamily = CustomFontFamily, lineHeight = 22.sp)
}

@Composable
private fun CenteredBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun MessageWithAction(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = message,
            fontSize = 14.sp,
            color = TextSecondaryLight,
            fontFamily = CustomFontFamily,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onAction) {
            Text(text = actionLabel, fontFamily = CustomFontFamily, color = Primary)
        }
    }
}

@Composable
private fun DeleteDialog(isDeleting: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Hapus laporan?", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold) },
        text = {
            Text(
                text = "Laporan pelanggaran ini akan dihapus dan tidak bisa dikembalikan.",
                fontFamily = CustomFontFamily
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isDeleting) {
                Text(text = if (isDeleting) "Menghapus..." else "Hapus", fontFamily = CustomFontFamily, color = Error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text(text = "Batal", fontFamily = CustomFontFamily)
            }
        }
    )
}

@Composable
private fun ApproveDialog(
    report: ViolationReport,
    isReviewing: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Setujui laporan?", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold) },
        text = {
            Text(
                text = "${ViolationFormat.points(report.type.points)} akan ditambahkan ke " +
                    "${report.students.size} siswa. Keputusan ini tidak bisa diubah.",
                fontFamily = CustomFontFamily
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isReviewing) {
                Text(
                    text = if (isReviewing) "Menyimpan..." else "Setujui",
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = Primary
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isReviewing) {
                Text(text = "Batal", fontFamily = CustomFontFamily)
            }
        }
    )
}

@Composable
private fun RejectDialog(
    state: RejectDialogState,
    isReviewing: Boolean,
    onNoteChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Tolak laporan", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                Text(
                    text = "Pelapor akan melihat alasan ini.",
                    fontSize = 13.sp,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.note,
                    onValueChange = onNoteChange,
                    label = { Text("Alasan penolakan", fontFamily = CustomFontFamily) },
                    isError = state.error != null,
                    enabled = !isReviewing,
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                state.error?.let { error ->
                    Spacer(Modifier.height(4.dp))
                    Text(text = error, fontSize = 12.sp, color = Error, fontFamily = CustomFontFamily)
                }
            }
        },
        confirmButton = {
            val enabled = state.canSubmit && !isReviewing
            TextButton(onClick = onConfirm, enabled = enabled) {
                Text(
                    text = if (isReviewing) "Menyimpan..." else "Tolak",
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) Error else TextSecondaryLight
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isReviewing) {
                Text(text = "Batal", fontFamily = CustomFontFamily)
            }
        }
    )
}

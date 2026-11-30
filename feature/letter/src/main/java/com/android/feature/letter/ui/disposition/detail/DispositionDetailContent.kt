package com.android.feature.letter.ui.disposition.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.components.preview.FilePreviewDialog
import com.android.core.designsystem.components.preview.rememberDownloadFile
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.LocalAppColors
import com.android.feature.letter.domain.model.disposition.DeadlineState
import com.android.feature.letter.domain.model.disposition.Disposition
import com.android.feature.letter.domain.model.disposition.DispositionEvent
import com.android.feature.letter.domain.model.disposition.DispositionFile
import com.android.feature.letter.domain.model.disposition.EventKind
import com.android.feature.letter.domain.model.disposition.IncomingLetter
import com.android.feature.letter.ui.components.SectionCard
import com.android.feature.letter.ui.components.TextInputField
import com.android.feature.letter.ui.disposition.DispositionFormat
import com.android.feature.letter.ui.disposition.components.DispositionChip
import com.android.feature.letter.ui.disposition.components.DispositionErrorState
import com.android.feature.letter.ui.disposition.components.FileList
import com.android.feature.letter.ui.disposition.components.InfoRow
import com.android.feature.letter.ui.disposition.components.DispositionTopBar
import com.android.feature.letter.util.downloadFile

class DispositionDetailActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onDispose: () -> Unit = {},
    val onForward: () -> Unit = {},
    val onClose: () -> Unit = {},
    val onCommentChange: (String) -> Unit = {},
    val onSendComment: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DispositionDetailContent(
    uiState: DispositionDetailUiState,
    actions: DispositionDetailActions,
    modifier: Modifier = Modifier,
) {
    var preview by remember { mutableStateOf<DispositionFile?>(null) }
    val download = rememberDownloadFile(enqueue = ::downloadFile)

    Scaffold(
        topBar = { DispositionTopBar(title = "Detail Disposisi", onBack = actions.onBack) },
        bottomBar = { if (uiState.hasActions) ActionBar(uiState, actions) },
        containerColor = BackgroundDefaultLight,
        modifier = modifier,
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                uiState.error != null -> DispositionErrorState(uiState.error, actions.onRetry, Modifier.align(Alignment.Center))
                else -> PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = actions.onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    DetailBody(uiState, actions) { preview = it }
                }
            }
        }
    }

    preview?.let { file ->
        val name = file.key.substringAfterLast('/')
        FilePreviewDialog(
            reference = file.key,
            title = name,
            onDismiss = { preview = null },
            onDownload = { url ->
                download(url, name)
                preview = null
            },
        )
    }
}

@Composable
private fun DetailBody(
    uiState: DispositionDetailUiState,
    actions: DispositionDetailActions,
    onOpenFile: (DispositionFile) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Dimens.CONTENT_VERTICAL_PADDING),
        verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING),
    ) {
        uiState.letter?.let { LetterSection(it, onOpenFile) }

        val disposition = uiState.disposition
        if (disposition != null) {
            DispositionSection(uiState, disposition, onOpenFile)
            FollowUpSection(disposition, uiState.replyLetterLine, onOpenFile)
            HistorySection(uiState.history, disposition)
        } else if (uiState.showNotDisposed) {
            SectionCard(title = "Disposisi") {
                Text(
                    text = "Surat ini belum didisposisi",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (uiState.canComment) CommentSection(uiState, actions)
    }
}

@Composable
private fun LetterSection(letter: IncomingLetter, onOpenFile: (DispositionFile) -> Unit) {
    SectionCard(title = "Surat Masuk") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoRow("Nomor surat masuk", letter.number)
            InfoRow("Asal surat", letter.senderName)
            InfoRow("Nomor surat", letter.senderLetterNumber)
            InfoRow("Tanggal surat", DispositionFormat.day(letter.senderLetterDate))
            InfoRow("Perihal", letter.subject)
            InfoRow("Sifat", letter.nature.label)
            InfoRow("Jenis", letter.letterTypeName)
            InfoRow("Tanggal terima", DispositionFormat.day(letter.receivedDate))
            if (letter.scans.isNotEmpty()) {
                Text("Berkas surat", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FileList(letter.scans, onOpenFile)
            }
        }
    }
}

@Composable
private fun DispositionSection(
    uiState: DispositionDetailUiState,
    disposition: Disposition,
    onOpenFile: (DispositionFile) -> Unit,
) {
    SectionCard(title = "Disposisi") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            uiState.chip?.let { DispositionChip(it) }
            InfoRow("Pemegang", disposition.item.holder?.name)
            InfoRow("Instruksi", disposition.item.instruction.label)
            InfoRow("Catatan", disposition.note)
            InfoRow(
                "Batas waktu",
                DispositionFormat.day(disposition.item.deadline) + deadlineStateSuffix(disposition.deadlineState),
            )
            InfoRow("Didisposisi oleh", disposition.disposedBy?.name)
            if (disposition.inputMode == "ON_INSTRUCTION") {
                Text(
                    text = "Diinput TU atas arahan kepala sekolah",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (disposition.sheetScans.isNotEmpty()) {
                Text("Lembar disposisi", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FileList(disposition.sheetScans, onOpenFile)
            }
        }
    }
}

private fun deadlineStateSuffix(state: DeadlineState): String =
    if (state == DeadlineState.UNKNOWN) "" else " (${state.label})"

@Composable
private fun FollowUpSection(disposition: Disposition, replyLine: String?, onOpenFile: (DispositionFile) -> Unit) {
    val hasContent = disposition.points != null || disposition.assignees.isNotEmpty() ||
        disposition.resultNote != null || disposition.proofs.isNotEmpty() || replyLine != null
    if (!hasContent) return
    SectionCard(title = "Tindak Lanjut") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoRow("Poin jawaban", disposition.points)
            if (disposition.assignees.isNotEmpty()) {
                InfoRow("Petugas yang ditugaskan", disposition.assignees.joinToString(", ") { it.name })
            }
            InfoRow("Catatan hasil", disposition.resultNote)
            if (disposition.proofs.isNotEmpty()) {
                Text("Bukti", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FileList(disposition.proofs, onOpenFile)
            }
            InfoRow("Surat balasan", replyLine)
        }
    }
}

@Composable
private fun HistorySection(history: List<DispositionEvent>, disposition: Disposition) {
    if (history.isEmpty()) return
    SectionCard(title = "Riwayat") {
        Column {
            history.forEachIndexed { index, event ->
                HistoryItem(
                    event = event,
                    text = DispositionFormat.describeEvent(event, onInstruction = disposition.inputMode == "ON_INSTRUCTION"),
                    isLast = index == history.lastIndex,
                )
            }
        }
    }
}

@Composable
private fun HistoryItem(event: DispositionEvent, text: String, isLast: Boolean) {
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(modifier = Modifier.width(16.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            if (!isLast) {
                Box(Modifier.padding(top = 10.dp).width(1.dp).fillMaxHeight().background(lineColor))
            }
            Box(Modifier.padding(top = 4.dp).size(10.dp).background(LocalAppColors.current.primary, CircleShape))
        }
        Column(modifier = Modifier.weight(1f).padding(bottom = 16.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                DispositionFormat.stamp(event.createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (event.kind == EventKind.COMMENTED && !event.note.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = event.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), MaterialTheme.shapes.small)
                        .padding(8.dp),
                )
            }
        }
    }
}

@Composable
private fun CommentSection(uiState: DispositionDetailUiState, actions: DispositionDetailActions) {
    SectionCard(title = "Komentar") {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextInputField(
                value = uiState.commentText,
                onValueChange = actions.onCommentChange,
                placeholder = "Tulis komentar untuk TU",
                singleLine = false,
                maxLines = 4,
                helperText = "${uiState.commentText.length}/$COMMENT_MAX_LENGTH",
                modifier = Modifier.weight(1f),
            )
            if (uiState.isSendingComment) {
                CircularProgressIndicator(Modifier.size(24.dp).padding(2.dp))
            } else {
                IconButton(onClick = actions.onSendComment, enabled = uiState.canSendComment) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim komentar")
                }
            }
        }
    }
}

@Composable
private fun ActionBar(uiState: DispositionDetailUiState, actions: DispositionDetailActions) {
    Surface(color = BackgroundPaperLight, shadowElevation = 8.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (uiState.canDispose) {
                ActionButton("Disposisi", primary = true, onClick = actions.onDispose, modifier = Modifier.weight(1f))
            }
            if (uiState.canForward) {
                ActionButton("Teruskan", primary = !uiState.canClose, onClick = actions.onForward, modifier = Modifier.weight(1f))
            }
            if (uiState.canClose) {
                ActionButton("Tutup Disposisi", primary = true, onClick = actions.onClose, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ActionButton(text: String, primary: Boolean, onClick: () -> Unit, modifier: Modifier) {
    if (primary) {
        androidx.compose.material3.Button(onClick = onClick, modifier = modifier) {
            Text(text, fontWeight = FontWeight.SemiBold)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) { Text(text, fontWeight = FontWeight.SemiBold) }
    }
}

package com.android.feature.letter.ui.outgoing.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.letter.ui.outgoing.components.approvalStepStates
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.components.preview.FilePreviewDialog
import com.android.core.designsystem.components.preview.rememberDownloadFile
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.LocalAppColors
import com.android.feature.letter.domain.model.disposition.ChipTone
import com.android.feature.letter.domain.model.disposition.DispositionFile
import com.android.feature.letter.domain.model.disposition.DispositionStatusChip
import com.android.feature.letter.domain.model.outgoing.OutgoingEvent
import com.android.feature.letter.domain.model.outgoing.OutgoingEventKind
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterDetail
import com.android.feature.letter.domain.model.outgoing.OutgoingVersion
import com.android.feature.letter.ui.components.ApprovalActionBar
import com.android.feature.letter.ui.components.ApprovalBarAction
import com.android.feature.letter.ui.components.ApprovalButtonStyle
import com.android.feature.letter.ui.components.ApprovalCheckIcon
import com.android.feature.letter.ui.components.ApprovalCloseIcon
import com.android.feature.letter.ui.components.ApprovalSendIcon
import com.android.feature.letter.ui.components.ApprovalUndoIcon
import com.android.feature.letter.ui.components.NoteActionSheet
import com.android.feature.letter.ui.components.SignedLetterCard
import com.android.feature.letter.ui.disposition.DispositionFormat
import com.android.feature.letter.ui.disposition.components.DispositionChip
import com.android.feature.letter.ui.disposition.components.DispositionErrorState
import com.android.feature.letter.ui.disposition.components.DispositionTopBar
import com.android.feature.letter.ui.disposition.components.FileList
import com.android.feature.letter.ui.outgoing.components.ApprovalProgress
import com.android.feature.letter.ui.outgoing.components.LetterFullScreenDialog
import com.android.feature.letter.ui.outgoing.components.LetterPaper
import com.android.feature.letter.ui.outgoing.components.ReadFullScreenButton
import com.android.feature.letter.util.downloadFile

class OutgoingLetterDetailActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onActionClick: (OutgoingAction) -> Unit = {},
    val onDismissSheet: () -> Unit = {},
    val onSubmit: (String) -> Unit = {},
    val onVersionClick: (OutgoingVersion) -> Unit = {},
    val onDismissVersion: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutgoingLetterDetailContent(
    uiState: OutgoingLetterDetailUiState,
    actions: OutgoingLetterDetailActions,
    modifier: Modifier = Modifier,
) {
    var preview by remember { mutableStateOf<DispositionFile?>(null) }
    val download = rememberDownloadFile(enqueue = ::downloadFile)

    Scaffold(
        topBar = { DispositionTopBar(title = "Detail Draf Surat", onBack = actions.onBack) },
        bottomBar = { if (uiState.actions.isNotEmpty()) OutgoingActionBar(uiState, actions) },
        containerColor = LocalAppColors.current.bodySolid,
        modifier = modifier,
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            val detail = uiState.detail
            when {
                uiState.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                uiState.error != null ->
                    DispositionErrorState(uiState.error, actions.onRetry, Modifier.align(Alignment.Center))
                detail != null -> PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = actions.onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    DetailBody(detail, actions.onVersionClick) { preview = it }
                }
            }
        }
    }

    uiState.sheet?.let { action ->
        NoteActionSheet(
            title = action.title,
            confirmLabel = action.confirmLabel,
            noteRequired = action.noteRequired,
            maxLength = OUTGOING_NOTE_MAX_LENGTH,
            isSubmitting = uiState.isSubmitting,
            destructive = action.isDestructive,
            warning = if (action == OutgoingAction.REJECT) "Draf yang ditolak tidak dapat diajukan ulang." else null,
            description = action.helper,
            confirmIcon = action.icon,
            onSubmit = actions.onSubmit,
            onDismiss = actions.onDismissSheet,
        )
    }

    uiState.selectedVersion?.let { version ->
        VersionSheet(version, actions.onDismissVersion)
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

private val OutgoingAction.helper: String
    get() = when (this) {
        OutgoingAction.FORWARD -> "Draf akan diteruskan ke kepala sekolah untuk disetujui."
        OutgoingAction.APPROVE -> "Draf akan disetujui dan dilanjutkan ke penomoran dan tanda tangan."
        OutgoingAction.RETURN -> "Pembuat draf akan menerima catatan ini untuk perbaikan."
        OutgoingAction.REJECT -> "Pembuat draf akan menerima alasan penolakan ini."
    }

private val OutgoingAction.icon: ImageVector
    get() = when (this) {
        OutgoingAction.FORWARD -> ApprovalSendIcon
        OutgoingAction.APPROVE -> ApprovalCheckIcon
        OutgoingAction.RETURN -> ApprovalUndoIcon
        OutgoingAction.REJECT -> ApprovalCloseIcon
    }

@Composable
private fun OutgoingActionBar(uiState: OutgoingLetterDetailUiState, actions: OutgoingLetterDetailActions) {
    fun bar(action: OutgoingAction, style: ApprovalButtonStyle, label: String = action.confirmLabel) =
        ApprovalBarAction(action, label, action.icon, style) { actions.onActionClick(action) }

    val primary = uiState.primaryAction?.let {
        bar(it, ApprovalButtonStyle.PRIMARY, if (it == OutgoingAction.FORWARD) "Teruskan ke Kepsek" else "Setujui")
    }
    val secondary = uiState.secondaryActions.map {
        bar(it, if (it == OutgoingAction.REJECT) ApprovalButtonStyle.ERROR_OUTLINED else ApprovalButtonStyle.NEUTRAL)
    }
    ApprovalActionBar(
        primary = primary,
        secondary = secondary,
        isSubmitting = uiState.isSubmitting,
        submittingId = uiState.sheet,
    )
}

@Composable
private fun DetailBody(
    detail: OutgoingLetterDetail,
    onVersionClick: (OutgoingVersion) -> Unit,
    onOpenFile: (DispositionFile) -> Unit,
) {
    var fullScreen by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Dimens.CONTENT_VERTICAL_PADDING),
        verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING),
    ) {
        HeroBlock(detail)
        detail.lastReturnNote?.let { ReturnNoteCard(it, detail.lastReturn) }

        detail.signedFile?.takeIf { it.key.isNotBlank() }?.let { signed ->
            SignedLetterCard(
                title = "Surat bertanda tangan",
                fileKey = signed.key,
                validity = detail.item.validity,
                detail = listOfNotNull(
                    detail.item.number,
                    detail.item.letterDate?.let { DispositionFormat.stamp(it) }
                ).joinToString(" \u00b7 "),
                invalidNote = "Surat ini tidak berlaku lagi."
            )
        }

        // A shared reader gets the signed letter alone: no body, concept, versions or events to draw.
        val showBody = detail.body.isNotBlank() || detail.draftFile != null || detail.signedFile == null
        if (showBody) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Isi Surat")
            if (detail.body.isBlank()) {
                Text(
                    text = "Isi surat kosong",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LetterPaper(detail.body)
                ReadFullScreenButton(onClick = { fullScreen = true }, modifier = Modifier.align(Alignment.End))
            }
            detail.draftFile?.let {
                Text("Konsep", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FileList(listOf(it), onOpenFile)
            }
        }

        if (detail.versions.isNotEmpty()) VersionsSection(detail.versions, onVersionClick)
        if (detail.events.isNotEmpty()) HistorySection(detail.events)
    }

    if (fullScreen) {
        LetterFullScreenDialog(detail.item.subject, detail.body) { fullScreen = false }
    }
}

/** The newest version that stores a return: who wrote the note and when. */
private val OutgoingLetterDetail.lastReturn: OutgoingVersion?
    get() = if (!status.isReturned) null else versions.filter { it.reason.isReturn }.maxByOrNull { it.number }

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    )
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
        shadowElevation = 1.dp,
        content = content,
    )
}

@Composable
private fun HeroBlock(detail: OutgoingLetterDetail) {
    val item = detail.item
    val tone = if (item.status.isReturned) ChipTone.WARNING else ChipTone.INFO
    Card {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DispositionChip(DispositionStatusChip(item.status.label, tone))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = listOf(item.letterTypeName, item.source.label)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                        .uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = item.subject,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (item.recipient.isNotBlank()) InfoLine("Kepada", item.recipient) { LineIcon(Icons.Rounded.Groups) }
                InfoLine("Dibuat oleh", item.createdBy?.name ?: "Akun dihapus") { InitialAvatar(item.createdBy?.name, 22.dp) }
                if (item.updatedAt.isNotBlank()) {
                    InfoLine("Diperbarui", DispositionFormat.relative(item.updatedAt)) { LineIcon(Icons.Rounded.Schedule) }
                }
            }
            if (approvalStepStates(item.status).isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ApprovalProgress(item.status)
            }
        }
    }
}

@Composable
private fun LineIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
}

@Composable
private fun InfoLine(label: String, value: String, leading: @Composable () -> Unit) {
    // The label sits above its value so a long addressee keeps the full width instead of wrapping beside a label column.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        leading()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun InitialAvatar(name: String?, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(size).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name?.trim()?.take(1)?.uppercase() ?: "?",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun ReturnNoteCard(note: String, version: OutgoingVersion?) {
    val warning = LocalAppColors.current.warning
    val warningText = LocalAppColors.current.warningText
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(warning.copy(alpha = 0.15f), RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = warningText, modifier = Modifier.size(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Catatan pengembalian",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = warningText,
            )
            Text(text = note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            version?.let {
                val by = listOfNotNull(it.author?.name, DispositionFormat.stamp(it.createdAt)).joinToString(", ")
                Text(
                    text = "— $by",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun VersionsSection(versions: List<OutgoingVersion>, onVersionClick: (OutgoingVersion) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Card {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel("Riwayat Versi (${versions.size})", Modifier.weight(1f))
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Tutup" else "Buka",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AnimatedVisibility(expanded) {
                Column(
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Newest first: the latest text is the one the reader wants.
                    versions.sortedByDescending { it.number }.forEach { VersionRow(it) { onVersionClick(it) } }
                }
            }
        }
    }
}

@Composable
private fun VersionRow(version: OutgoingVersion, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(BorderRadius.md))
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "V${version.number}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), RoundedCornerShape(BorderRadius.sm))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = version.reason.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = listOfNotNull(version.author?.name, DispositionFormat.stamp(version.createdAt)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            version.note?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VersionSheet(version: OutgoingVersion, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Versi ${version.number} · ${version.reason.label}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (version.body.isBlank()) {
                Text(
                    text = "Versi ini tidak memiliki isi surat",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LetterPaper(version.body)
            }
        }
    }
}

@Composable
private fun HistorySection(events: List<OutgoingEvent>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Riwayat")
        Card {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
                events.forEachIndexed { index, event -> HistoryItem(event, isLast = index == events.lastIndex) }
            }
        }
    }
}

private fun OutgoingEventKind.icon(): ImageVector = when (this) {
    OutgoingEventKind.CREATED -> Icons.Rounded.Edit
    OutgoingEventKind.SUBMITTED, OutgoingEventKind.FORWARDED -> Icons.AutoMirrored.Rounded.Send
    OutgoingEventKind.RETURNED -> Icons.Rounded.Replay
    OutgoingEventKind.APPROVED -> Icons.Rounded.Check
    OutgoingEventKind.REJECTED -> Icons.Rounded.Close
    OutgoingEventKind.NUMBERED -> Icons.Rounded.Tag
    OutgoingEventKind.SIGNATURE_CHANGED -> Icons.Rounded.Draw
    OutgoingEventKind.COMPLETED -> Icons.Rounded.CheckCircle
    OutgoingEventKind.SHARED -> Icons.Rounded.Share
    OutgoingEventKind.CANCELLED, OutgoingEventKind.INVALIDATED -> Icons.Rounded.Block
    OutgoingEventKind.UNKNOWN -> Icons.Rounded.FiberManualRecord
}

@Composable
private fun HistoryItem(event: OutgoingEvent, isLast: Boolean) {
    val colors = LocalAppColors.current
    val tone: Color = when (event.kind) {
        OutgoingEventKind.RETURNED -> colors.warningText
        OutgoingEventKind.APPROVED, OutgoingEventKind.COMPLETED -> colors.successText
        OutgoingEventKind.REJECTED, OutgoingEventKind.CANCELLED, OutgoingEventKind.INVALIDATED -> colors.errorText
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(modifier = Modifier.width(28.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            if (!isLast) {
                Box(Modifier.padding(top = 28.dp).width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
            }
            Box(
                modifier = Modifier.size(28.dp).background(tone.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(event.kind.icon(), contentDescription = null, tint = tone, modifier = Modifier.size(16.dp))
            }
        }
        Column(modifier = Modifier.weight(1f).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "${event.kind.label} oleh ${event.actor?.name ?: "Akun dihapus"}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                DispositionFormat.stamp(event.createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            event.note?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(BorderRadius.sm))
                        .padding(8.dp),
                )
            }
        }
    }
}

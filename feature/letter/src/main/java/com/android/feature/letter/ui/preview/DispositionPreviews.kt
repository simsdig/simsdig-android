package com.android.feature.letter.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.letter.domain.model.disposition.DeadlineState
import com.android.feature.letter.domain.model.disposition.Decision
import com.android.feature.letter.domain.model.disposition.Disposition
import com.android.feature.letter.domain.model.disposition.DispositionCan
import com.android.feature.letter.domain.model.disposition.DispositionEvent
import com.android.feature.letter.domain.model.disposition.DispositionFile
import com.android.feature.letter.domain.model.disposition.DispositionFileType
import com.android.feature.letter.domain.model.disposition.DispositionListItem
import com.android.feature.letter.domain.model.disposition.DispositionResult
import com.android.feature.letter.domain.model.disposition.DispositionRoles
import com.android.feature.letter.domain.model.disposition.DispositionStatus
import com.android.feature.letter.domain.model.disposition.DispositionView
import com.android.feature.letter.domain.model.disposition.EventKind
import com.android.feature.letter.domain.model.disposition.IncomingLetter
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.model.disposition.Nature
import com.android.feature.letter.domain.model.disposition.Person
import com.android.feature.letter.domain.model.disposition.PositionOption
import com.android.feature.letter.ui.disposition.close.DispositionCloseActions
import com.android.feature.letter.ui.disposition.close.DispositionCloseContent
import com.android.feature.letter.ui.disposition.close.DispositionCloseUiState
import com.android.feature.letter.ui.disposition.close.ProofFile
import com.android.feature.letter.ui.disposition.close.ProofStatus
import com.android.feature.letter.ui.disposition.components.RecipientPickerState
import com.android.feature.letter.ui.disposition.components.SelectedRecipient
import com.android.feature.letter.ui.disposition.detail.DispositionDetailActions
import com.android.feature.letter.ui.disposition.detail.DispositionDetailContent
import com.android.feature.letter.ui.disposition.detail.DispositionDetailUiState
import com.android.feature.letter.ui.disposition.dispose.DispositionDisposeActions
import com.android.feature.letter.ui.disposition.dispose.DispositionDisposeContent
import com.android.feature.letter.ui.disposition.dispose.DispositionDisposeUiState
import com.android.feature.letter.ui.disposition.forward.DispositionForwardActions
import com.android.feature.letter.ui.disposition.forward.DispositionForwardContent
import com.android.feature.letter.ui.disposition.forward.DispositionForwardUiState
import com.android.feature.letter.ui.disposition.inbox.DispositionInboxActions
import com.android.feature.letter.ui.disposition.inbox.DispositionInboxContent
import com.android.feature.letter.ui.disposition.inbox.DispositionInboxUiState
import com.android.feature.letter.ui.disposition.inbox.InboxRow
import com.android.feature.letter.ui.disposition.inbox.InboxTab
import com.android.feature.letter.ui.disposition.inbox.InboxTabState
import com.android.feature.letter.ui.disposition.inbox.InboxTarget
import com.android.feature.letter.domain.model.disposition.DispositionStatusChip
import com.android.feature.letter.domain.model.disposition.ChipTone

@Preview(name = "Light", widthDp = 412, heightDp = 915, showBackground = true)
@Preview(
    name = "Dark",
    widthDp = 412,
    heightDp = 915,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
internal annotation class DispositionStatePreviews

@Composable
private fun Frame(content: @Composable () -> Unit) {
    CoreAppTheme {
        Box(modifier = Modifier.fillMaxSize().background(BackgroundBodySolid)) { content() }
    }
}

private val kepsek = Person("u-1", "Kepala Sekolah")
private val budi = Person("u-5", "Pak Budi")
private val ratna = Person("u-9", "Bu Ratna")

private val letter = IncomingLetter(
    id = "il-1",
    number = "012/SM/2026",
    receivedDate = "2026-11-22",
    senderName = "Dinas Pendidikan",
    senderLetterNumber = "B/421/DP/2026",
    senderLetterDate = "2026-11-20",
    subject = "Undangan rapat koordinasi kurikulum",
    nature = Nature.URGENT,
    letterTypeId = "ltd-incoming-general",
    letterTypeName = "Surat Umum",
    scans = listOf(DispositionFile(DispositionFileType.DOCUMENT, "scan/surat-undangan.pdf")),
)

private val item = DispositionListItem(
    id = "d-1",
    status = DispositionStatus.OPEN,
    result = null,
    decision = null,
    instruction = Instruction.FOLLOW_UP,
    deadline = "2026-11-27",
    deadlineState = DeadlineState.ON_TRACK,
    holder = budi,
    draftByHolder = false,
    pointsSentAt = null,
    closedAt = null,
    createdAt = "2026-11-23T01:00:00.000Z",
    updatedAt = "2026-11-23T03:00:00.000Z",
    letter = letter,
)

private val disposition = Disposition(
    item = item,
    note = "Mohon dihadiri dan dilaporkan hasilnya.",
    inputMode = "DIRECT",
    disposedBy = kepsek,
    createdBy = null,
    sheetScans = emptyList(),
    points = null,
    assignees = emptyList(),
    resultNote = null,
    proofs = emptyList(),
    events = listOf(
        DispositionEvent("e-2", EventKind.FORWARDED, budi, ratna, budi, "Waka Kurikulum", Instruction.FOLLOW_UP, null, null, null, "2026-11-23T03:00:00.000Z"),
        DispositionEvent("e-1", EventKind.DISPOSED, kepsek, budi, null, null, Instruction.FOLLOW_UP, "Mohon dihadiri", "2026-11-27", null, "2026-11-23T01:00:00.000Z"),
        DispositionEvent("e-3", EventKind.COMMENTED, Person("u-tu", "Staf TU"), null, null, null, null, "Surat balasan menunggu poin jawaban.", null, null, "2026-11-23T04:00:00.000Z"),
    ),
    replyLetter = null,
)

private val can = DispositionCan(
    dispose = false, record = false, forward = true, close = true, replaceRecipient = false,
    changeDeadline = false, comment = true, recordMeeting = false, draftReply = false,
)

private val rows = listOf(
    InboxRow(
        target = InboxTarget.Disposition("il-1"), letterId = "il-1", subject = "Undangan rapat koordinasi kurikulum", sender = "Dinas Pendidikan",
        letterNumber = "012/SM/2026", instruction = "Tindak lanjuti", deadline = "Batas 27 Nov 2026",
        holder = "Pak Budi", chip = DispositionStatusChip("Didisposisi", ChipTone.INFO),
    ),
    InboxRow(
        target = InboxTarget.Disposition("il-2"), letterId = "il-2", subject = "Permohonan peminjaman aula", sender = "SMK Mitra",
        letterNumber = null, instruction = "Siapkan balasan", deadline = "Batas 24 Nov 2026",
        holder = "Bu Ratna", chip = DispositionStatusChip("Lewat batas waktu", ChipTone.ERROR),
    ),
)

private val picker = RecipientPickerState(
    visible = false,
    allPositions = listOf(
        PositionOption("p-1", "Waka Kurikulum", ratna),
        PositionOption("p-2", "Waka Sarpras", null),
    ),
)

@DispositionStatePreviews
@Composable
private fun InboxPreview() = Frame {
    DispositionInboxContent(
        uiState = DispositionInboxUiState(
            isLoadingRoles = false,
            roles = DispositionRoles(tu = false, reader = true, principal = true, coordinator = false, watch = true),
            tabStates = mapOf(InboxTab.HELD to InboxTabState(rows = rows, loaded = true, page = 1)),
        ),
        actions = DispositionInboxActions(),
    )
}

@DispositionStatePreviews
@Composable
private fun InboxEmptyPreview() = Frame {
    DispositionInboxContent(
        uiState = DispositionInboxUiState(
            isLoadingRoles = false,
            roles = DispositionRoles(tu = false, reader = true, principal = false, coordinator = false, watch = false),
            tabStates = mapOf(InboxTab.HELD to InboxTabState(loaded = true)),
        ),
        actions = DispositionInboxActions(),
    )
}

@DispositionStatePreviews
@Composable
private fun DetailPreview() = Frame {
    DispositionDetailContent(
        uiState = DispositionDetailUiState(
            isLoading = false,
            letter = letter,
            view = DispositionView(disposition, can, null),
            commentText = "Siap, akan dikerjakan.",
        ),
        actions = DispositionDetailActions(),
    )
}

@DispositionStatePreviews
@Composable
private fun DisposePreview() = Frame {
    DispositionDisposeContent(
        uiState = DispositionDisposeUiState(
            isLoading = false,
            letter = letter,
            nature = Nature.URGENT,
            recipient = SelectedRecipient(
                com.android.feature.letter.domain.model.disposition.DispositionRecipient.Position("p-1"),
                "Waka Kurikulum (Bu Ratna)",
            ),
            deadline = "2026-11-25",
            errors = mapOf("instruction" to "Pilih instruksi"),
        ),
        picker = picker,
        actions = DispositionDisposeActions(),
    )
}

@DispositionStatePreviews
@Composable
private fun ForwardPreview() = Frame {
    DispositionForwardContent(
        uiState = DispositionForwardUiState(
            isLoading = false,
            dispositionId = "d-1",
            subject = letter.subject,
            deadline = "2026-11-27",
        ),
        picker = picker,
        actions = DispositionForwardActions(),
    )
}

@DispositionStatePreviews
@Composable
private fun CloseExecutedPreview() = Frame {
    DispositionCloseContent(
        uiState = DispositionCloseUiState(
            isLoading = false,
            dispositionId = "d-1",
            letter = letter,
            result = DispositionResult.EXECUTED,
            note = "Sudah dihadiri.",
            proofs = listOf(
                ProofFile(0, "scan-1.jpg", DispositionFileType.PHOTO, ProofStatus.DONE, "k1"),
                ProofFile(1, "notulen.pdf", DispositionFileType.DOCUMENT, ProofStatus.UPLOADING),
            ),
        ),
        assigneePicker = picker,
        actions = DispositionCloseActions(),
    )
}

@DispositionStatePreviews
@Composable
private fun CloseLoanPreview() = Frame {
    DispositionCloseContent(
        uiState = DispositionCloseUiState(
            isLoading = false,
            dispositionId = "d-1",
            letter = letter.copy(followUpEffect = "ROOM_BOOKING"),
            result = DispositionResult.REPLIED,
            decision = Decision.GRANTED,
        ),
        assigneePicker = picker,
        actions = DispositionCloseActions(),
    )
}

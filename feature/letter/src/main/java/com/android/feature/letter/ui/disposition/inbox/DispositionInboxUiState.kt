package com.android.feature.letter.ui.disposition.inbox

import com.android.feature.letter.domain.model.Letter
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.ChipTone
import com.android.feature.letter.domain.model.disposition.DispositionListItem
import com.android.feature.letter.domain.model.disposition.DispositionListView
import com.android.feature.letter.domain.model.disposition.DispositionRoles
import com.android.feature.letter.domain.model.StatusChip
import com.android.feature.letter.domain.model.disposition.dispositionChip
import com.android.feature.letter.domain.model.disposition.IncomingLetter
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterListItem
import com.android.feature.letter.domain.model.outgoing.OutgoingRoles
import com.android.feature.letter.ui.disposition.DispositionFormat

enum class InboxTab(val label: String, val view: DispositionListView?) {
    HELD("Perlu Ditindaklanjuti", DispositionListView.HELD),
    INVOLVED("Riwayat", DispositionListView.INVOLVED),
    PENDING("Menunggu Disposisi", null),
    MONITOR("Pantauan", DispositionListView.MONITOR),
    REVIEW("Pemeriksaan Draf", null),
    APPROVAL("Persetujuan Draf", null),
    REQUESTS("Pengajuan", null),
}

/** Where a row opens: the three tab families are three different entities behind three different screens. */
sealed interface InboxTarget {
    data class Disposition(val incomingLetterId: String) : InboxTarget
    data class Outgoing(val outgoingLetterId: String) : InboxTarget
    data class Request(val letterId: String) : InboxTarget
}

/** One list row; [letterId] is the incoming letter, which is what the detail screen is keyed by. */
data class InboxRow(
    val target: InboxTarget,
    val letterId: String,
    val subject: String,
    val sender: String,
    val letterNumber: String?,
    val instruction: String? = null,
    val deadline: String? = null,
    val holder: String? = null,
    val received: String? = null,
    val nature: String? = null,
    val chip: StatusChip? = null,
    /** Secondary lines of an outgoing draft or a request (recipient, type, author, applicant, date). */
    val details: List<String> = emptyList(),
    val style: InboxRowStyle = InboxRowStyle.DISPOSITION,
    /** Presentation parts of an outgoing draft or a request card; the lists above stay the data. */
    val typeName: String? = null,
    val author: String? = null,
    val recipient: String? = null,
    val dateLabel: String? = null,
)

enum class InboxRowStyle { DISPOSITION, OUTGOING, REQUEST }

data class InboxTabState(
    val rows: List<InboxRow> = emptyList(),
    val page: Int = 0,
    val hasMore: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val loaded: Boolean = false,
)

data class DispositionInboxUiState(
    val isLoadingRoles: Boolean = true,
    val rolesError: String? = null,
    val roles: DispositionRoles? = null,
    /** Null when the call failed, which only hides the draft tabs. */
    val outgoingRoles: OutgoingRoles? = null,
    /** The approvals probe found something, or the user is principal; once true the tab stays. */
    val requestsVisible: Boolean = false,
    val selected: InboxTab = InboxTab.HELD,
    val tabStates: Map<InboxTab, InboxTabState> = emptyMap(),
    val onlyOverdue: Boolean = false,
) {
    /** TU's entry flow is web-only, so Menunggu Disposisi is the principal's alone. */
    val tabs: List<InboxTab>
        get() = buildList {
            add(InboxTab.HELD)
            add(InboxTab.INVOLVED)
            if (roles?.principal == true) add(InboxTab.PENDING)
            if (roles?.watch == true) add(InboxTab.MONITOR)
            if (outgoingRoles?.coordinator == true) add(InboxTab.REVIEW)
            if (outgoingRoles?.principal == true) add(InboxTab.APPROVAL)
            if (requestsVisible || outgoingRoles?.principal == true) add(InboxTab.REQUESTS)
        }

    val current: InboxTabState get() = tabStates[selected] ?: InboxTabState()

    val showsHolder: Boolean get() = selected == InboxTab.INVOLVED || selected == InboxTab.MONITOR

    val showsOverdueFilter: Boolean get() = selected == InboxTab.MONITOR
}

sealed interface DispositionInboxEffect {
    data class ShowToast(val message: String, val isError: Boolean = true) : DispositionInboxEffect
    data object NavigateBack : DispositionInboxEffect
    data class NavigateToDetail(val incomingLetterId: String) : DispositionInboxEffect
    data class NavigateToOutgoing(val outgoingLetterId: String) : DispositionInboxEffect
    data class NavigateToRequest(val letterId: String) : DispositionInboxEffect
}

internal fun DispositionListItem.toRow(): InboxRow = InboxRow(
    target = InboxTarget.Disposition(letter.id),
    letterId = letter.id,
    subject = letter.subject,
    sender = letter.senderName,
    letterNumber = letter.number,
    instruction = instruction.label,
    deadline = DispositionFormat.deadline(deadline),
    holder = holder?.name,
    chip = dispositionChip(this),
)

internal fun IncomingLetter.toPendingRow(): InboxRow = InboxRow(
    target = InboxTarget.Disposition(id),
    letterId = id,
    subject = subject,
    sender = senderName,
    letterNumber = number,
    received = "Diterima ${DispositionFormat.day(receivedDate)}",
    nature = nature.label,
)

internal fun OutgoingLetterListItem.toRow(): InboxRow = InboxRow(
    target = InboxTarget.Outgoing(id),
    letterId = id,
    subject = subject,
    sender = "Kepada: $recipient",
    letterNumber = null,
    details = listOfNotNull(
        letterTypeName.takeIf { it.isNotBlank() },
        createdBy?.let { "Dibuat oleh ${it.name}" },
        "Diperbarui ${DispositionFormat.day(updatedAt)}",
    ),
    chip = StatusChip(status.label, if (status.isReturned) ChipTone.WARNING else ChipTone.INFO),
    style = InboxRowStyle.OUTGOING,
    typeName = letterTypeName.takeIf { it.isNotBlank() },
    author = createdBy?.name,
    recipient = recipient.takeIf { it.isNotBlank() },
    dateLabel = DispositionFormat.relative(updatedAt),
)

internal fun Letter.toRequestRow(): InboxRow = InboxRow(
    target = InboxTarget.Request(id.orEmpty()),
    letterId = id.orEmpty(),
    subject = subject ?: "Tanpa Judul",
    sender = applicantName ?: "-",
    letterNumber = null,
    details = listOfNotNull(
        typeName ?: letterType?.let { LetterType.fromApiKey(it).label },
        "Diajukan ${DispositionFormat.day(createdAt)}",
    ),
    style = InboxRowStyle.REQUEST,
    typeName = typeName ?: letterType?.let { LetterType.fromApiKey(it).label },
    dateLabel = DispositionFormat.relative(createdAt),
)

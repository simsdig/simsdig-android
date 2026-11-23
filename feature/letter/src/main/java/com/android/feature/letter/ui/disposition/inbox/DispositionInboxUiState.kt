package com.android.feature.letter.ui.disposition.inbox

import com.android.feature.letter.domain.model.disposition.DispositionListItem
import com.android.feature.letter.domain.model.disposition.DispositionListView
import com.android.feature.letter.domain.model.disposition.DispositionRoles
import com.android.feature.letter.domain.model.disposition.DispositionStatusChip
import com.android.feature.letter.domain.model.disposition.IncomingLetter
import com.android.feature.letter.ui.disposition.DispositionFormat

enum class InboxTab(val label: String, val view: DispositionListView?) {
    HELD("Perlu Ditindaklanjuti", DispositionListView.HELD),
    INVOLVED("Riwayat", DispositionListView.INVOLVED),
    PENDING("Menunggu Disposisi", null),
    MONITOR("Pantauan", DispositionListView.MONITOR),
}

/** One list row; [letterId] is the incoming letter, which is what the detail screen is keyed by. */
data class InboxRow(
    val letterId: String,
    val subject: String,
    val sender: String,
    val letterNumber: String?,
    val instruction: String? = null,
    val deadline: String? = null,
    val holder: String? = null,
    val received: String? = null,
    val nature: String? = null,
    val chip: DispositionStatusChip? = null,
)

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
        }

    val current: InboxTabState get() = tabStates[selected] ?: InboxTabState()

    val showsHolder: Boolean get() = selected == InboxTab.INVOLVED || selected == InboxTab.MONITOR

    val showsOverdueFilter: Boolean get() = selected == InboxTab.MONITOR
}

sealed interface DispositionInboxEffect {
    data class ShowToast(val message: String, val isError: Boolean = true) : DispositionInboxEffect
    data object NavigateBack : DispositionInboxEffect
    data class NavigateToDetail(val incomingLetterId: String) : DispositionInboxEffect
}

internal fun DispositionListItem.toRow(): InboxRow = InboxRow(
    letterId = letter.id,
    subject = letter.subject,
    sender = letter.senderName,
    letterNumber = letter.number,
    instruction = instruction.label,
    deadline = DispositionFormat.deadline(deadline),
    holder = holder?.name,
    chip = DispositionStatusChip.of(this),
)

internal fun IncomingLetter.toPendingRow(): InboxRow = InboxRow(
    letterId = id,
    subject = subject,
    sender = senderName,
    letterNumber = number,
    received = "Diterima ${DispositionFormat.day(receivedDate)}",
    nature = nature.label,
)

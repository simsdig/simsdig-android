package com.android.feature.letter.ui.list

import com.android.feature.letter.domain.model.request.RequestStage
import com.android.feature.letter.ui.components.DocumentRow
import com.android.feature.letter.ui.components.LetterItemData

enum class LetterListTab(val label: String) {
    REQUESTS("Pengajuan"),
    DOCUMENTS("Dokumen"),
    APPROVALS("Persetujuan"),
}

/**
 * The status filters of Pengajuan. "Diproses" is everything TU has in hand (filed without approval,
 * approved and waiting, in process); "Menunggu persetujuan" is only what an approver still has to answer.
 */
enum class LetterListFilter(val label: String, val stages: Set<RequestStage>?) {
    ALL("Semua", null),
    AWAITING_APPROVAL("Menunggu persetujuan", setOf(RequestStage.AWAITING_APPROVAL)),
    PROCESSING(
        "Diproses",
        setOf(RequestStage.SUBMITTED, RequestStage.APPROVED_AWAITING_TU, RequestStage.PROCESSING),
    ),
    RETURNED("Dikembalikan", setOf(RequestStage.RETURNED)),
    SCHEDULED("Dijadwalkan", setOf(RequestStage.SCHEDULED)),
    DONE("Selesai", setOf(RequestStage.DONE)),
    REJECTED("Ditolak", setOf(RequestStage.REJECTED)),
    CANCELLED("Dibatalkan", setOf(RequestStage.CANCELLED));

    /** The older flow's plain words filter with their request equivalents: Menunggu and Diproses sit under Diproses. */
    fun matches(stage: RequestStage): Boolean = stages?.contains(stage.asRequestStage()) ?: true

    companion object {
        /** An unknown label shows everything rather than nothing. */
        fun fromLabel(label: String): LetterListFilter = entries.firstOrNull { it.label == label } ?: ALL
    }
}

private fun RequestStage.asRequestStage(): RequestStage = when (this) {
    RequestStage.WAITING, RequestStage.IN_REVIEW -> RequestStage.PROCESSING
    RequestStage.REVISION -> RequestStage.RETURNED
    RequestStage.ACCEPTED -> RequestStage.DONE
    else -> this
}

/** The shared half of Dokumen, paged; my own finished requests come from the request list. */
data class SharedDocumentsState(
    val rows: List<DocumentRow> = emptyList(),
    /** Set once the first page was asked for, so the tab loads on first open and not before. */
    val requested: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val page: Int = 0,
    val hasMore: Boolean = false,
    val error: String? = null,
)

/** One request waiting for the reader's approval, as the card shows it. */
data class ApprovalRow(
    val id: String,
    val subject: String,
    val applicant: String,
    val typeName: String?,
    /** "Diajukan 23 Nov 2026". */
    val submitted: String,
    /** "Hari ini 14.09", "Kemarin" or a short date. */
    val relativeDate: String,
)

/** Persetujuan: the requests waiting for the reader's answer, paged. */
data class ApprovalsState(
    val rows: List<ApprovalRow> = emptyList(),
    /** Once true the tab stays, even if a later read comes back empty. */
    val visible: Boolean = false,
    /** Set once a first page was read, by the probe or by opening the tab. */
    val requested: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val page: Int = 0,
    val hasMore: Boolean = false,
    val error: String? = null,
)

data class LetterListUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val letters: List<LetterItemData> = emptyList(),
    val filteredLetters: List<LetterItemData> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: String = LetterListFilter.ALL.label,
    val filterOptions: List<String> = LetterListFilter.entries.map { it.label },
    val isFilterMenuExpanded: Boolean = false,
    val canCreateLetter: Boolean = false,
    val error: String? = null,
    val selectedTab: LetterListTab = LetterListTab.REQUESTS,
    val shared: SharedDocumentsState = SharedDocumentsState(),
    val approvals: ApprovalsState = ApprovalsState(),
) {
    /** Why Pengajuan is empty when it could not be read. A search or filter without a match is no failure. */
    val loadError: String? get() = error?.takeIf { !isLoading && letters.isEmpty() }

    val tabs: List<LetterListTab>
        get() = buildList {
            add(LetterListTab.REQUESTS)
            add(LetterListTab.DOCUMENTS)
            if (approvals.visible) add(LetterListTab.APPROVALS)
        }

    /** My finished requests with a signed letter and the shared ones, newest first, narrowed by the search box. */
    val documents: List<DocumentRow>
        get() {
            val merged = letters.mapNotNull { it.document } + shared.rows
            val query = searchQuery.trim()
            val matching = if (query.isEmpty()) {
                merged
            } else {
                merged.filter {
                    it.title.contains(query, ignoreCase = true) ||
                        it.typeName.contains(query, ignoreCase = true) ||
                        it.detail.contains(query, ignoreCase = true)
                }
            }
            return matching.sortedByDescending { it.sortAt }
        }

    val isDocumentsLoading: Boolean get() = shared.isLoading || (isLoading && letters.isEmpty())

    /** Dokumen has two halves, so with nothing to show it names the one that never arrived. */
    val documentsError: String?
        get() {
            val missing = shared.error?.takeIf { shared.rows.isEmpty() } ?: error?.takeIf { letters.isEmpty() }
            return missing?.takeIf { !isDocumentsLoading && documents.isEmpty() }
        }
}

sealed interface LetterListEffect {
    data class ShowToast(val message: String) : LetterListEffect
    data object NavigateBack : LetterListEffect
    data object NavigateToCreate : LetterListEffect
    data class NavigateToDetail(val letterId: String) : LetterListEffect
    data class NavigateToOutgoingDetail(val outgoingLetterId: String) : LetterListEffect
}

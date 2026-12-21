package com.android.feature.violation.ui.list

import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.model.ViolationReportFilter
import com.android.feature.violation.domain.model.ViolationStatus
import java.time.LocalDate

/** The form and the detail both set this on the list's back stack entry; the list reads it once and resets it. */
const val VIOLATION_REFRESH_KEY = "violation_refresh"

enum class ViolationStatusFilter(val label: String, val status: ViolationStatus?) {
    ALL("Semua", null),
    PENDING("Menunggu", ViolationStatus.PENDING),
    APPROVED("Disetujui", ViolationStatus.APPROVED),
    REJECTED("Ditolak", ViolationStatus.REJECTED)
}

data class ViolationListUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val reports: List<ViolationReport> = emptyList(),
    val searchQuery: String = "",
    val statusFilter: ViolationStatusFilter = ViolationStatusFilter.ALL,
    val dateFrom: LocalDate? = null,
    val dateTo: LocalDate? = null,
    /** Why the first page failed; the full-screen retry shows it when there is nothing to list. */
    val error: String? = null,
    /** The last page that landed, not the one being asked for. */
    val page: Int = 0,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: String? = null,
    /** Moves whenever a page lands, which re-arms load-more even when the row count does not change. */
    val pagesLanded: Int = 0,
    /** Core lists every reporter's reports for `manage:violation`, so the card has to say whose each one is. */
    val isManager: Boolean = false
) {
    /** What is sent: a search shorter than three characters is dropped here, as Core would refuse it. */
    val filter: ViolationReportFilter
        get() {
            val raw = ViolationReportFilter(
                search = searchQuery,
                status = statusFilter.status,
                from = dateFrom,
                to = dateTo
            )
            return raw.copy(search = raw.effectiveSearch)
        }

    val isFiltering: Boolean
        get() = filter.let { it.search != null || it.status != null || it.from != null || it.to != null }

    val isBusy: Boolean
        get() = isLoading || isLoadingMore || isRefreshing

    val showsFullScreenError: Boolean
        get() = error != null && reports.isEmpty() && !isLoading

    val emptyDescription: String
        get() = if (isFiltering) {
            "Tidak ada laporan yang sesuai dengan filter ini."
        } else {
            "Belum ada laporan pelanggaran.\nLaporkan pelanggaran dengan menekan tombol di bawah."
        }
}

sealed interface ViolationListEffect {
    data class ShowToast(val message: String) : ViolationListEffect
    data class NavigateToDetail(val violationId: String) : ViolationListEffect
    data object NavigateToCreate : ViolationListEffect
    data object NavigateToPoints : ViolationListEffect
    data object NavigateBack : ViolationListEffect
}

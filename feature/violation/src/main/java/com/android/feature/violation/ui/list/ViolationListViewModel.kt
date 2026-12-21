package com.android.feature.violation.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.feature.violation.domain.model.ViolationRules
import com.android.feature.violation.domain.usecase.GetViolationReportsUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

class ViolationListViewModel(
    private val getReports: GetViolationReportsUseCase,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ViolationListUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ViolationListEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    /** A newer first page, or a filter change, replaces the read in flight so a slow old answer cannot land last. */
    private var loadJob: Job? = null

    init {
        observeManagerAccess()
        loadFirstPage()
    }

    private fun observeManagerAccess() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                _uiState.update { it.copy(isManager = ability.can(AccessCatalog.manageViolation)) }
            }
        }
    }

    fun onSearchChange(query: String) {
        val before = _uiState.value.filter.search
        _uiState.update { it.copy(searchQuery = query) }
        // Typing under the minimum, or editing within a search already sent, changes nothing Core would see.
        if (_uiState.value.filter.search != before) restart()
    }

    fun onStatusSelected(filter: ViolationStatusFilter) {
        if (_uiState.value.statusFilter == filter) return
        _uiState.update { it.copy(statusFilter = filter) }
        restart()
    }

    fun onDateFromChange(date: LocalDate?) {
        val to = _uiState.value.dateTo
        if (date != null && to != null && to.isBefore(date)) return refuseRange()
        if (_uiState.value.dateFrom == date) return
        _uiState.update { it.copy(dateFrom = date) }
        restart()
    }

    fun onDateToChange(date: LocalDate?) {
        val from = _uiState.value.dateFrom
        if (date != null && from != null && date.isBefore(from)) return refuseRange()
        if (_uiState.value.dateTo == date) return
        _uiState.update { it.copy(dateTo = date) }
        restart()
    }

    fun onClearDates() {
        if (_uiState.value.dateFrom == null && _uiState.value.dateTo == null) return
        _uiState.update { it.copy(dateFrom = null, dateTo = null) }
        restart()
    }

    /** The rows stay until the new first page lands, so a pull offline does not empty the list. */
    fun refresh() {
        loadJob?.cancel()
        _uiState.update { it.copy(isRefreshing = true, isLoadingMore = false, loadMoreError = null) }
        loadFirstPage()
    }

    /** `page` moves only when the next page lands, so a failed one is asked for again on the next scroll or from Coba lagi. */
    fun loadMore() {
        val state = _uiState.value
        if (state.isBusy || !state.hasMore) return
        loadPage(state.page + 1)
    }

    fun retry() {
        _uiState.update { it.copy(isLoading = true, error = null) }
        loadFirstPage()
    }

    fun openReport(violationId: String) {
        if (violationId.isBlank()) return
        send(ViolationListEffect.NavigateToDetail(violationId))
    }

    fun openCreate() = send(ViolationListEffect.NavigateToCreate)

    fun openPoints() {
        if (_uiState.value.isManager) send(ViolationListEffect.NavigateToPoints)
    }

    fun navigateBack() = send(ViolationListEffect.NavigateBack)

    private fun refuseRange() = send(ViolationListEffect.ShowToast("Tanggal sampai tidak boleh sebelum tanggal dari"))

    private fun restart() {
        loadJob?.cancel()
        _uiState.update {
            it.copy(
                reports = emptyList(),
                page = 0,
                hasMore = false,
                isLoading = true,
                isRefreshing = false,
                isLoadingMore = false,
                error = null,
                loadMoreError = null
            )
        }
        loadFirstPage()
    }

    private fun loadFirstPage() = loadPage(1)

    private fun loadPage(page: Int) {
        val filter = _uiState.value.filter
        loadJob = viewModelScope.launch {
            getReports(filter = filter, page = page, limit = ViolationRules.DEFAULT_PAGE_SIZE).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update {
                        when {
                            page > 1 -> it.copy(isLoadingMore = true, loadMoreError = null)
                            it.isRefreshing -> it
                            else -> it.copy(isLoading = true)
                        }
                    }
                    is Resource.Success -> {
                        val data = resource.data
                        _uiState.update {
                            val incoming = data?.items.orEmpty()
                            val merged = if (page == 1) incoming else it.reports + incoming
                            it.copy(
                                reports = merged.distinctBy { report -> report.id },
                                page = page,
                                hasMore = data?.hasMore == true,
                                pagesLanded = it.pagesLanded + 1,
                                isLoading = false,
                                isRefreshing = false,
                                isLoadingMore = false,
                                error = null,
                                loadMoreError = null
                            )
                        }
                    }
                    is Resource.Error -> {
                        val message = resource.message ?: "Gagal memuat laporan pelanggaran"
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                isLoadingMore = false,
                                error = if (page == 1) message else it.error,
                                loadMoreError = if (page > 1) message else null
                            )
                        }
                        // A later page answers on its own row with Coba lagi, so a retry offline does not toast each time.
                        if (page == 1) send(ViolationListEffect.ShowToast(message))
                    }
                    else -> {}
                }
            }
        }
    }

    private fun send(effect: ViolationListEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }
}

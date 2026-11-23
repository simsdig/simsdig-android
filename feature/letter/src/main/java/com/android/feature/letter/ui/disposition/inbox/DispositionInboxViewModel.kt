package com.android.feature.letter.ui.disposition.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.model.outgoing.OutgoingLetterStatus
import com.android.feature.letter.domain.model.outgoing.OutgoingRoles
import com.android.feature.letter.domain.usecase.GetLetterApprovalsUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingRolesUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingTasksUseCase
import com.android.feature.letter.domain.usecase.disposition.GetDispositionRolesUseCase
import com.android.feature.letter.domain.usecase.disposition.GetDispositionsUseCase
import com.android.feature.letter.domain.usecase.disposition.GetPendingLettersUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DispositionInboxViewModel(
    private val getRoles: GetDispositionRolesUseCase,
    private val getDispositions: GetDispositionsUseCase,
    private val getPendingLetters: GetPendingLettersUseCase,
    private val getOutgoingRoles: GetOutgoingRolesUseCase,
    private val getOutgoingTasks: GetOutgoingTasksUseCase,
    private val getLetterApprovals: GetLetterApprovalsUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DispositionInboxUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<DispositionInboxEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private val jobs = mutableMapOf<InboxTab, Job>()

    init {
        loadRoles()
    }

    fun loadRoles() {
        _uiState.update { it.copy(isLoadingRoles = true, rolesError = null) }
        viewModelScope.launch {
            // Independent reads. Only the disposition roles are fatal: without the outgoing roles or the
            // approvals probe the screen is the disposition inbox it was before, minus those tabs.
            val (result, outgoing, probe) = coroutineScope {
                val rolesCall = async { getRoles() }
                val outgoingCall = async { getOutgoingRoles() }
                val probeCall = async { getLetterApprovals(1) }
                Triple(rolesCall.await(), outgoingCall.await(), probeCall.await())
            }
            when (result) {
                is Resource.Success -> {
                    val outgoingRoles: OutgoingRoles? = (outgoing as? Resource.Success)?.data
                    val probeTotal = (probe as? Resource.Success)?.data?.total ?: 0
                    _uiState.update {
                        it.copy(
                            isLoadingRoles = false,
                            roles = result.data,
                            outgoingRoles = outgoingRoles,
                            requestsVisible = it.requestsVisible || probeTotal > 0,
                        )
                    }
                    loadFirstPage(InboxTab.HELD)
                }
                else -> _uiState.update {
                    it.copy(isLoadingRoles = false, rolesError = result.message ?: "Gagal memuat disposisi")
                }
            }
        }
    }

    fun onTabSelected(tab: InboxTab) {
        if (tab !in _uiState.value.tabs) return
        _uiState.update { it.copy(selected = tab) }
        val state = _uiState.value.tabStates[tab]
        if (state == null || !state.loaded && !state.isLoading) loadFirstPage(tab)
    }

    fun onRefresh() = loadFirstPage(_uiState.value.selected, refreshing = true)

    fun onRetry() {
        if (_uiState.value.roles == null) loadRoles() else loadFirstPage(_uiState.value.selected)
    }

    fun onLoadMore() {
        val tab = _uiState.value.selected
        val state = _uiState.value.current
        if (!state.hasMore || state.isLoading || state.isRefreshing || state.isLoadingMore) return
        fetch(tab, state.page + 1)
    }

    fun onOverdueChange(onlyOverdue: Boolean) {
        if (_uiState.value.onlyOverdue == onlyOverdue) return
        _uiState.update { it.copy(onlyOverdue = onlyOverdue) }
        loadFirstPage(InboxTab.MONITOR)
    }

    /** A detail below changed something: the open tab reloads now and the others when they are next opened. */
    fun onDispositionChanged() {
        val current = _uiState.value.selected
        _uiState.update { state ->
            state.copy(tabStates = state.tabStates.mapValues { (tab, tabState) ->
                if (tab == current) tabState else tabState.copy(loaded = false)
            })
        }
        loadFirstPage(current, refreshing = _uiState.value.current.rows.isNotEmpty())
    }

    fun onRowClick(target: InboxTarget) {
        when (target) {
            is InboxTarget.Disposition ->
                if (target.incomingLetterId.isNotBlank()) send(DispositionInboxEffect.NavigateToDetail(target.incomingLetterId))
            is InboxTarget.Outgoing ->
                if (target.outgoingLetterId.isNotBlank()) send(DispositionInboxEffect.NavigateToOutgoing(target.outgoingLetterId))
            is InboxTarget.Request ->
                if (target.letterId.isNotBlank()) send(DispositionInboxEffect.NavigateToRequest(target.letterId))
        }
    }

    fun navigateBack() = send(DispositionInboxEffect.NavigateBack)

    private fun loadFirstPage(tab: InboxTab, refreshing: Boolean = false) {
        updateTab(tab) { it.copy(isLoading = !refreshing, isRefreshing = refreshing, isLoadingMore = false, error = null) }
        fetch(tab, 1)
    }

    private fun fetch(tab: InboxTab, page: Int) {
        jobs[tab]?.cancel()
        if (page > 1) updateTab(tab) { it.copy(isLoadingMore = true) }
        jobs[tab] = viewModelScope.launch {
            when (val result = request(tab, page)) {
                is Resource.Success -> {
                    val data = result.data ?: DispositionPage(emptyList(), page, 0, false)
                    updateTab(tab) { old ->
                        val rows = if (page == 1) data.items else (old.rows + data.items).distinctBy { it.target }
                        old.copy(
                            rows = rows,
                            page = data.page,
                            hasMore = data.hasMore,
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            error = null,
                            loaded = true,
                        )
                    }
                }
                else -> {
                    val message = result.message ?: "Gagal memuat disposisi"
                    val hadRows = page > 1 || _uiState.value.tabStates[tab]?.rows?.isNotEmpty() == true
                    updateTab(tab) {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            // Rows already on screen stay; only an empty tab shows the error with a retry.
                            error = if (hadRows) it.error else message,
                        )
                    }
                    if (hadRows) send(DispositionInboxEffect.ShowToast(message))
                }
            }
        }
    }

    private suspend fun request(tab: InboxTab, page: Int): Resource<DispositionPage<InboxRow>> {
        when (tab) {
            InboxTab.REVIEW -> return outgoingTasks(OutgoingLetterStatus.AWAITING_REVIEW, page)
            InboxTab.APPROVAL -> return outgoingTasks(OutgoingLetterStatus.AWAITING_APPROVAL, page)
            InboxTab.REQUESTS -> return when (val result = getLetterApprovals(page)) {
                // A request without an id can be neither opened nor keyed in the list, so it is left out as outgoing rows are.
                is Resource.Success -> Resource.Success(
                    result.data.mapPage { it.toRequestRow() }.let { page -> page.copy(items = page.items.filter { row -> (row.target as? InboxTarget.Request)?.letterId?.isNotBlank() == true }) },
                )
                else -> Resource.Error(result.message ?: "Gagal memuat pengajuan")
            }
            else -> Unit
        }
        val view = tab.view
        if (view == null) {
            return when (val result = getPendingLetters(page)) {
                is Resource.Success -> Resource.Success(result.data.mapPage { it.toPendingRow() })
                else -> Resource.Error(result.message ?: "Gagal memuat disposisi")
            }
        }
        val overdue = tab == InboxTab.MONITOR && _uiState.value.onlyOverdue
        return when (val result = getDispositions(view, overdue, page)) {
            is Resource.Success -> Resource.Success(result.data.mapPage { it.toRow() })
            else -> Resource.Error(result.message ?: "Gagal memuat disposisi")
        }
    }

    private suspend fun outgoingTasks(
        status: OutgoingLetterStatus,
        page: Int,
    ): Resource<DispositionPage<InboxRow>> = when (val result = getOutgoingTasks(status, page)) {
        is Resource.Success -> Resource.Success(result.data.mapPage { it.toRow() })
        else -> Resource.Error(result.message ?: "Gagal memuat draf surat")
    }

    private fun <T, R> DispositionPage<T>?.mapPage(transform: (T) -> R): DispositionPage<R> =
        if (this == null) DispositionPage(emptyList(), 1, 0, false)
        else DispositionPage(items.map(transform), page, total, hasMore)

    private fun updateTab(tab: InboxTab, transform: (InboxTabState) -> InboxTabState) {
        _uiState.update { state ->
            state.copy(tabStates = state.tabStates + (tab to transform(state.tabStates[tab] ?: InboxTabState())))
        }
    }

    private fun send(effect: DispositionInboxEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }
}

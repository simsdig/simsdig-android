package com.android.feature.letter.ui.disposition.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.DispositionPage
import com.android.feature.letter.domain.usecase.disposition.GetDispositionRolesUseCase
import com.android.feature.letter.domain.usecase.disposition.GetDispositionsUseCase
import com.android.feature.letter.domain.usecase.disposition.GetPendingLettersUseCase
import kotlinx.coroutines.Job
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
            when (val result = getRoles()) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isLoadingRoles = false, roles = result.data) }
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

    fun onRowClick(incomingLetterId: String) {
        if (incomingLetterId.isBlank()) return
        send(DispositionInboxEffect.NavigateToDetail(incomingLetterId))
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
                        val rows = if (page == 1) data.items else (old.rows + data.items).distinctBy { it.letterId }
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

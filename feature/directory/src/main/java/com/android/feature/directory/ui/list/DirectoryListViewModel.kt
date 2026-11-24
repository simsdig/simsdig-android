package com.android.feature.directory.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.directory.domain.DirectoryChangeSignal
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryPerson
import com.android.core.common.user.editor.ProfileOption
import com.android.feature.directory.domain.model.Gender
import com.android.feature.directory.domain.usecase.GetDirectoryPeopleUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DirectoryListViewModel(
    private val getDirectoryPeople: GetDirectoryPeopleUseCase,
    private val changes: DirectoryChangeSignal,
) : ViewModel() {

    init {
        viewModelScope.launch {
            changes.changes.collect { if (started) loadFirstPage(refresh = true) }
        }
    }

    private val _uiState = MutableStateFlow(DirectoryListUiState())
    val uiState = _uiState.asStateFlow()

    // Buffered so trySend never silently drops an effect while no collector is suspended yet.
    private val _effect = Channel<DirectoryListEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var loadJob: Job? = null
    private var appendJob: Job? = null

    // Whether `loadJob` is a search typed in the box, the only kind a short query may cancel.
    private var loadIsSearch = false

    // A first load, filter or refresh that a search cancelled before its first page landed. Until one
    // lands, the rows on screen do not match the filters, so a search cut short has to load them again.
    private var baseLoadOwed = false

    private var started = false
    private var nextPage = 1

    /**
     * Called from the screen with the nav argument. Idempotent: the screen re-runs its
     * `LaunchedEffect` on recomposition-with-same-key, and a second call must not refetch.
     */
    fun start(kind: DirectoryKind) {
        if (started) return
        started = true
        _uiState.update { it.copy(kind = kind) }
        loadFirstPage(refresh = false)
    }

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
        val trimmed = query.trim()
        if (trimmed.isNotEmpty() && trimmed.length < MIN_SEARCH_LENGTH) {
            // Only a search may be dropped here. Any other load must reach its last emission, the one that
            // takes its spinner down and lets loadMore run again.
            if (loadIsSearch && loadJob?.isActive == true) {
                loadJob?.cancel()
                if (baseLoadOwed) {
                    loadFirstPage(refresh = false)
                } else {
                    _uiState.update { it.copy(loading = false, refreshing = false) }
                }
            }
            return
        }
        if (loadJob?.isActive == true && !loadIsSearch) baseLoadOwed = true
        loadJob?.cancel()
        loadIsSearch = true
        loadJob = viewModelScope.launch {
            if (trimmed.isNotEmpty()) delay(SEARCH_DEBOUNCE_MILLIS)
            loadFirstPageNow(refresh = false)
        }
    }

    fun onGenderChange(gender: Gender?) {
        _uiState.update { it.copy(selectedGender = gender) }
        loadFirstPage(refresh = false)
    }

    fun onEmploymentStatusChange(status: ProfileOption?) {
        _uiState.update { it.copy(selectedEmploymentStatus = status) }
        loadFirstPage(refresh = false)
    }

    fun clearFilters() {
        _uiState.update { it.copy(selectedGender = null, selectedEmploymentStatus = null) }
        loadFirstPage(refresh = false)
    }

    fun openPerson(person: DirectoryPerson) {
        _effect.trySend(DirectoryListEffect.NavigateToDetail(person.id, person.userId))
    }

    fun refresh() = loadFirstPage(refresh = true)

    fun retry() = loadFirstPage(refresh = false)

    fun loadMore() {
        val state = _uiState.value
        if (!state.hasMore || state.isBusy) return
        if (appendJob?.isActive == true || loadJob?.isActive == true) return
        appendJob = viewModelScope.launch { loadPage(page = nextPage, append = true, refresh = false) }
    }

    private fun loadFirstPage(refresh: Boolean) {
        loadJob?.cancel()
        loadIsSearch = false
        loadJob = viewModelScope.launch { loadFirstPageNow(refresh) }
    }

    private suspend fun loadFirstPageNow(refresh: Boolean) {
        appendJob?.cancel()
        loadPage(page = 1, append = false, refresh = refresh)
    }

    private suspend fun loadPage(page: Int, append: Boolean, refresh: Boolean) {
        val state = _uiState.value
        val search = state.query.trim().takeIf { it.length >= MIN_SEARCH_LENGTH }
        getDirectoryPeople(
            kind = state.kind,
            page = page,
            limit = PAGE_SIZE,
            search = search,
            gender = state.selectedGender?.apiValue,
            employmentStatus = state.selectedEmploymentStatus
                ?.takeIf { state.kind.supportsEmploymentStatus }
                ?.value,
        ).collect { result ->
            when (result) {
                is Resource.Loading -> _uiState.update {
                    it.copy(
                        loading = !append && !refresh && it.people.isEmpty(),
                        refreshing = refresh,
                        loadingMore = append,
                        error = null,
                    )
                }

                is Resource.Success -> {
                    if (!append) baseLoadOwed = false
                    val data = result.data
                    val incoming = data?.people.orEmpty()
                    nextPage = (data?.page ?: page) + 1
                    _uiState.update {
                        // De-duplicate on id: a record inserted server-side between two page
                        // requests shifts the offset window and can repeat a row, which would crash
                        // the LazyColumn on its duplicate key.
                        val merged = if (append) {
                            val seen = it.people.mapTo(mutableSetOf()) { person -> person.id }
                            it.people + incoming.filter { person -> seen.add(person.id) }
                        } else {
                            incoming
                        }
                        it.copy(
                            loading = false,
                            refreshing = false,
                            loadingMore = false,
                            people = merged,
                            total = data?.total ?: merged.size,
                            hasMore = data?.hasMore ?: false,
                            error = null,
                        )
                    }
                }

                is Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            loading = false,
                            refreshing = false,
                            loadingMore = false,
                            error = if (append) it.error else result.message,
                        )
                    }
                    _effect.trySend(
                        DirectoryListEffect.ShowToast(
                            result.message ?: "Gagal memuat data ${state.kind.title.lowercase()}",
                            ToastType.ERROR,
                        ),
                    )
                }

                else -> Unit
            }
        }
    }

    companion object {
        const val MIN_SEARCH_LENGTH = 3
        const val SEARCH_DEBOUNCE_MILLIS = 300L

        const val PAGE_SIZE = 25

        const val PREFETCH_DISTANCE = 5
    }
}

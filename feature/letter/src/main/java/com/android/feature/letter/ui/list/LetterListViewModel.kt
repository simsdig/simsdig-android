package com.android.feature.letter.ui.list

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SyncSessionUseCase
import com.android.core.common.session.SessionRepository
import com.android.feature.letter.domain.usecase.GetUserLettersUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetSharedDocumentsUseCase
import com.android.feature.letter.ui.LetterUiMapper
import com.android.feature.letter.ui.components.DocumentRow
import com.android.feature.letter.ui.components.DocumentSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LetterListViewModel(
    private val getUserLettersUseCase: GetUserLettersUseCase,
    private val sessionRepository: SessionRepository,
    private val syncSessionUseCase: SyncSessionUseCase,
    private val getSharedDocumentsUseCase: GetSharedDocumentsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LetterListUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LetterListEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        loadLetters()
        observeCreateLetterAccess()
    }

    private fun observeCreateLetterAccess() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                _uiState.update { it.copy(canCreateLetter = ability.can(AccessCatalog.submitLetter)) }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        filterLetters()
    }

    fun selectFilter(filter: String) {
        _uiState.update { it.copy(selectedFilter = filter, isFilterMenuExpanded = false) }
        filterLetters()
    }

    fun toggleFilterMenu(isExpanded: Boolean) {
        _uiState.update { it.copy(isFilterMenuExpanded = isExpanded) }
    }

    fun refresh() {
        loadLetters(isRefresh = true)
        syncPermissions()
        if (_uiState.value.shared.requested) loadShared(page = 1, isRefresh = true)
    }

    /** Dokumen reads the shared letters the first time it opens, not when the screen does. */
    fun selectTab(tab: LetterListTab) {
        _uiState.update { it.copy(selectedTab = tab, isFilterMenuExpanded = false) }
        if (tab == LetterListTab.DOCUMENTS && !_uiState.value.shared.requested) loadShared(page = 1, isRefresh = false)
    }

    fun retryDocuments() = loadShared(page = 1, isRefresh = false)

    /** Asks for the next page when the list reaches its end; one request at a time. */
    fun loadMoreDocuments() {
        val shared = _uiState.value.shared
        if (!shared.hasMore || shared.isLoading || shared.isLoadingMore || shared.isRefreshing) return
        loadShared(page = shared.page + 1, isRefresh = false)
    }

    fun onDocumentClick(document: DocumentRow) = when (document.source) {
        DocumentSource.REQUEST -> navigateToDetail(document.id)
        DocumentSource.SHARED -> sendEffect(LetterListEffect.NavigateToOutgoingDetail(document.id))
    }

    // The shared read in flight. A first-page read (open, retry, pull to refresh) supersedes it, so a slow
    // page 2 can never land after the fresh page 1 and put old rows back.
    private var sharedJob: Job? = null
    private var sharedGeneration = 0

    private fun loadShared(page: Int, isRefresh: Boolean) {
        if (page == 1) sharedJob?.cancel()
        val generation = ++sharedGeneration
        _uiState.update {
            it.copy(
                shared = it.shared.copy(
                    requested = true,
                    isLoading = page == 1 && !isRefresh,
                    isRefreshing = page == 1 && isRefresh,
                    isLoadingMore = page > 1,
                    error = null,
                )
            )
        }
        sharedJob = viewModelScope.launch {
            val result = getSharedDocumentsUseCase(page)
            if (generation != sharedGeneration) return@launch
            when (result) {
                is Resource.Success -> {
                    val data = result.data
                    val rows = data?.items.orEmpty().map { LetterUiMapper.toDocument(it) }
                    _uiState.update {
                        val kept = if (page == 1) emptyList() else it.shared.rows
                        it.copy(
                            shared = it.shared.copy(
                                // A refetched page never repeats a row already shown.
                                rows = (kept + rows).distinctBy { row -> row.key },
                                isLoading = false,
                                isRefreshing = false,
                                isLoadingMore = false,
                                page = data?.page ?: page,
                                hasMore = data?.hasMore == true,
                            )
                        )
                    }
                }
                else -> {
                    val message = result.message ?: "Terjadi kesalahan"
                    _uiState.update {
                        it.copy(
                            shared = it.shared.copy(
                                isLoading = false,
                                isRefreshing = false,
                                isLoadingMore = false,
                                error = message,
                            )
                        )
                    }
                    sendEffect(LetterListEffect.ShowToast(message))
                }
            }
        }
    }

    private fun syncPermissions() {
        viewModelScope.launch {
            syncSessionUseCase()
        }
    }

    fun navigateBack() = sendEffect(LetterListEffect.NavigateBack)

    fun navigateToCreate() = sendEffect(LetterListEffect.NavigateToCreate)

    fun navigateToDetail(letterId: String) = sendEffect(LetterListEffect.NavigateToDetail(letterId))

    // Only the newest read may write the list: a slow first read must not land over the reload a create asked for.
    private var lettersJob: Job? = null

    private fun loadLetters(isRefresh: Boolean = false) {
        lettersJob?.cancel()
        lettersJob = viewModelScope.launch {
            getUserLettersUseCase(forceRefresh = isRefresh).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        if (isRefresh) {
                            _uiState.update { it.copy(isRefreshing = true) }
                        } else {
                            _uiState.update { it.copy(isLoading = true) }
                        }
                    }
                    is Resource.Success -> {
                        val letterList = resource.data?.map { LetterUiMapper.toUiModel(it) } ?: emptyList()
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                letters = letterList,
                                error = null
                            )
                        }
                        filterLetters()
                    }
                    is Resource.Error -> {

                        sendEffect(LetterListEffect.ShowToast(resource.message ?: "Terjadi kesalahan"))

                        Log.e("LetterListViewModel", "Error loading letters: ${resource.message}")

                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                error = resource.message ?: "Terjadi kesalahan"
                            )
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    private fun filterLetters() {
        val state = _uiState.value
        val filtered = state.letters.filter { letter ->
            val matchesSearch = letter.title.contains(state.searchQuery, ignoreCase = true) ||
                    letter.description.contains(state.searchQuery, ignoreCase = true)

            val matchesFilter = LetterListFilter.fromLabel(state.selectedFilter).matches(letter.stage)
            matchesSearch && matchesFilter
        }

        _uiState.update { it.copy(filteredLetters = filtered) }
    }

    private fun sendEffect(effect: LetterListEffect) {
        viewModelScope.launch {
            _effect.trySend(effect)
        }
    }
}

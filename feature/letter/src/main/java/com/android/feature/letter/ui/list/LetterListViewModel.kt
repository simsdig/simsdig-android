package com.android.feature.letter.ui.list

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SyncSessionUseCase
import com.android.core.common.time.SchoolTimeZone
import com.android.core.common.user.model.UserType
import com.android.feature.letter.domain.usecase.GetLetterApprovalsUseCase
import com.android.feature.letter.domain.usecase.GetUserLettersUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetOutgoingRolesUseCase
import com.android.feature.letter.domain.usecase.outgoing.GetSharedDocumentsUseCase
import com.android.feature.letter.ui.LetterUiMapper
import com.android.feature.letter.ui.components.DocumentRow
import com.android.feature.letter.ui.components.DocumentSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LetterListViewModel(
    private val getUserLettersUseCase: GetUserLettersUseCase,
    private val sessionRepository: SessionRepository,
    private val syncSessionUseCase: SyncSessionUseCase,
    private val getSharedDocumentsUseCase: GetSharedDocumentsUseCase,
    private val getLetterApprovalsUseCase: GetLetterApprovalsUseCase,
    private val getOutgoingRolesUseCase: GetOutgoingRolesUseCase,
    private val schoolTimeZone: SchoolTimeZone
) : ViewModel() {

    private val _uiState = MutableStateFlow(LetterListUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LetterListEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        loadLetters()
        observeCreateLetterAccess()
        probeApprovals()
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
        // Back from a decision on Detail Surat lands here too: the request answered leaves Persetujuan.
        val approvals = _uiState.value.approvals
        when {
            approvals.visible && approvals.requested -> loadApprovals(page = 1, isRefresh = true)
            !approvals.visible -> probeApprovals()
        }
    }

    /** Pull to refresh on Persetujuan reads only its own list. */
    fun refreshApprovals() = loadApprovals(page = 1, isRefresh = true)

    fun retryApprovals() = loadApprovals(page = 1, isRefresh = false)

    /** Asks for the next page when the list reaches its end; one request at a time. */
    fun loadMoreApprovals() {
        val approvals = _uiState.value.approvals
        if (!approvals.hasMore || approvals.isLoading || approvals.isLoadingMore || approvals.isRefreshing) return
        loadApprovals(page = approvals.page + 1, isRefresh = false)
    }

    // A student's phone never asks. A failed read, including a 404 from a Core without the endpoint, only leaves the tab out.
    private var probeJob: Job? = null

    private fun probeApprovals() {
        if (probeJob?.isActive == true) return
        probeJob = viewModelScope.launch {
            if (UserType.fromString(sessionRepository.getCachedUserType()) == UserType.STUDENT) return@launch
            val (roles, probe) = coroutineScope {
                val rolesCall = async { getOutgoingRolesUseCase() }
                val probeCall = async { getLetterApprovalsUseCase(1) }
                rolesCall.await() to probeCall.await()
            }
            val isPrincipal = (roles as? Resource.Success)?.data?.principal == true
            val first = (probe as? Resource.Success)?.data
            if (!isPrincipal && first?.items.isNullOrEmpty()) return@launch
            _uiState.update {
                // Once visible it stays, and a read the user already started is not overwritten.
                if (it.approvals.requested || first == null) {
                    it.copy(approvals = it.approvals.copy(visible = true))
                } else {
                    it.copy(
                        approvals = it.approvals.copy(
                            visible = true,
                            requested = true,
                            rows = first.items.toApprovalRows(),
                            page = first.page,
                            hasMore = first.hasMore,
                        )
                    )
                }
            }
        }
    }

    // The approvals read in flight; a first-page read supersedes it so a slow page 2 cannot land over fresh rows.
    private var approvalsJob: Job? = null
    private var approvalsGeneration = 0

    // The last error stays until a read lands, or an empty tab would say there is nothing while it asks again.
    private fun loadApprovals(page: Int, isRefresh: Boolean) {
        if (page == 1) approvalsJob?.cancel()
        val generation = ++approvalsGeneration
        _uiState.update {
            it.copy(
                approvals = it.approvals.copy(
                    requested = true,
                    isLoading = page == 1 && !isRefresh,
                    isRefreshing = page == 1 && isRefresh,
                    isLoadingMore = page > 1,
                )
            )
        }
        approvalsJob = viewModelScope.launch {
            val result = getLetterApprovalsUseCase(page)
            if (generation != approvalsGeneration) return@launch
            when (result) {
                is Resource.Success -> {
                    val data = result.data
                    val rows = data?.items.orEmpty().toApprovalRows()
                    _uiState.update {
                        val kept = if (page == 1) emptyList() else it.approvals.rows
                        it.copy(
                            approvals = it.approvals.copy(
                                rows = (kept + rows).distinctBy { row -> row.id },
                                isLoading = false,
                                isRefreshing = false,
                                isLoadingMore = false,
                                page = data?.page ?: page,
                                hasMore = data?.hasMore == true,
                                error = null,
                            )
                        )
                    }
                }
                else -> {
                    val message = result.message ?: "Terjadi kesalahan"
                    val hadRows = _uiState.value.approvals.rows.isNotEmpty()
                    _uiState.update {
                        it.copy(
                            approvals = it.approvals.copy(
                                isLoading = false,
                                isRefreshing = false,
                                isLoadingMore = false,
                                // Rows already on screen stay; only an empty tab shows the error with Coba Lagi.
                                error = if (hadRows) null else message,
                            )
                        )
                    }
                    if (hadRows) sendEffect(LetterListEffect.ShowToast(message))
                }
            }
        }
    }

    /** Dokumen reads the shared letters the first time it opens, not when the screen does. */
    fun selectTab(tab: LetterListTab) {
        _uiState.update { it.copy(selectedTab = tab, isFilterMenuExpanded = false) }
        if (tab == LetterListTab.DOCUMENTS && !_uiState.value.shared.requested) loadShared(page = 1, isRefresh = false)
        if (tab == LetterListTab.APPROVALS) {
            val approvals = _uiState.value.approvals
            if (!approvals.visible) {
                _uiState.update { it.copy(selectedTab = LetterListTab.REQUESTS) }
            } else if (!approvals.requested) {
                loadApprovals(page = 1, isRefresh = false)
            }
        }
    }

    /** Dokumen also shows my own finished requests, so a retry reads them again when they never arrived. */
    fun retryDocuments() {
        if (_uiState.value.loadError != null) loadLetters(forceRefresh = true)
        loadShared(page = 1, isRefresh = false)
    }

    /** Asks for the next page when the list reaches its end; one request at a time. */
    fun loadMoreDocuments() {
        val shared = _uiState.value.shared
        if (!shared.hasMore || shared.isLoading || shared.isLoadingMore || shared.isRefreshing) return
        loadShared(page = shared.page + 1, isRefresh = false)
    }

    fun onApprovalClick(row: ApprovalRow) = navigateToDetail(row.id)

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
                )
            )
        }
        sharedJob = viewModelScope.launch {
            val result = getSharedDocumentsUseCase(page)
            if (generation != sharedGeneration) return@launch
            when (result) {
                is Resource.Success -> {
                    val data = result.data
                    val rows = data?.items.orEmpty().map { LetterUiMapper.toDocument(it, schoolTimeZone.zone()) }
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
                                error = null,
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

    private fun loadLetters(isRefresh: Boolean = false, forceRefresh: Boolean = isRefresh) {
        lettersJob?.cancel()
        lettersJob = viewModelScope.launch {
            getUserLettersUseCase(forceRefresh = forceRefresh).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        if (isRefresh) {
                            _uiState.update { it.copy(isRefreshing = true) }
                        } else {
                            _uiState.update { it.copy(isLoading = true) }
                        }
                    }
                    is Resource.Success -> {
                        val zone = schoolTimeZone.zone()
                        val letterList = resource.data?.map { LetterUiMapper.toUiModel(it, zone) } ?: emptyList()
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

package com.android.feature.violation.ui.points

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.feature.violation.domain.model.ViolationRules
import com.android.feature.violation.domain.model.forFilter
import com.android.feature.violation.domain.usecase.GetClassOptionsUseCase
import com.android.feature.violation.domain.usecase.GetStudentPointsUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ViolationPointsViewModel(
    private val getStudentPoints: GetStudentPointsUseCase,
    private val getClassOptions: GetClassOptionsUseCase,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ViolationPointsUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ViolationPointsEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    /** A newer first page, or a filter change, replaces the read in flight so a slow old answer cannot land last. */
    private var loadJob: Job? = null

    init {
        loadClasses()
        loadFirstPage()
    }

    // The filter is a convenience: without `read:class`, or when the list fails, the ranking still works unfiltered.
    private fun loadClasses() {
        viewModelScope.launch {
            if (!sessionRepository.getAbilityFlow().first().can(AccessCatalog.readClass)) return@launch
            getClassOptions().collect { resource ->
                if (resource is Resource.Success) {
                    _uiState.update { it.copy(classes = resource.data.orEmpty().forFilter()) }
                }
            }
        }
    }

    fun onSearchChange(query: String) {
        val before = _uiState.value.filter.search
        _uiState.update { it.copy(searchQuery = query) }
        if (_uiState.value.filter.search != before) restart()
    }

    fun onClassSelected(classId: String?) {
        if (_uiState.value.classId == classId) return
        _uiState.update { it.copy(classId = classId) }
        restart()
    }

    fun onAtLimitToggled() {
        _uiState.update { it.copy(atLimitOnly = !it.atLimitOnly) }
        restart()
    }

    fun refresh() {
        loadJob?.cancel()
        _uiState.update { it.copy(isRefreshing = true, isLoadingMore = false, loadMoreError = null) }
        loadFirstPage()
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isBusy || !state.hasMore) return
        loadPage(state.page + 1)
    }

    fun retry() {
        _uiState.update { it.copy(isLoading = true, error = null) }
        loadFirstPage()
    }

    fun openStudent(studentId: String) {
        if (studentId.isBlank()) return
        send(ViolationPointsEffect.NavigateToStudent(studentId))
    }

    fun navigateBack() = send(ViolationPointsEffect.NavigateBack)

    private fun restart() {
        loadJob?.cancel()
        _uiState.update {
            it.copy(
                students = emptyList(),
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
            getStudentPoints(filter = filter, page = page, limit = ViolationRules.DEFAULT_PAGE_SIZE).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update {
                        when {
                            page > 1 -> it.copy(isLoadingMore = true, loadMoreError = null)
                            it.isRefreshing -> it
                            else -> it.copy(isLoading = true)
                        }
                    }
                    is Resource.Success -> _uiState.update {
                        val incoming = resource.data?.items.orEmpty()
                        val merged = if (page == 1) incoming else it.students + incoming
                        it.copy(
                            students = merged.distinctBy { row -> row.studentId },
                            page = page,
                            hasMore = resource.data?.hasMore == true,
                            pagesLanded = it.pagesLanded + 1,
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            error = null,
                            loadMoreError = null
                        )
                    }
                    is Resource.Error -> {
                        val message = resource.message ?: "Gagal mengambil data poin siswa"
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                isLoadingMore = false,
                                error = if (page == 1) message else it.error,
                                loadMoreError = if (page > 1) message else null
                            )
                        }
                        if (page == 1) send(ViolationPointsEffect.ShowToast(message))
                    }
                    else -> {}
                }
            }
        }
    }

    private fun send(effect: ViolationPointsEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }
}

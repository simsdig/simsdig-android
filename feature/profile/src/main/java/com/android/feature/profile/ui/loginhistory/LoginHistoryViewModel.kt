package com.android.feature.profile.ui.loginhistory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.profile.domain.model.LoginHistoryPage
import com.android.feature.profile.domain.usecase.GetLoginHistoryUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Riwayat Masuk: `GET /api/users/me/login-history`, a page at a time. The route names no user, so
 * whose history it is comes from the token the request carries, and this screen cannot ask for
 * anyone else's. Read page by page because the retention window keeps up to a year of rows.
 */
class LoginHistoryViewModel(
    private val getLoginHistory: GetLoginHistoryUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginHistoryUiState())
    val uiState = _uiState.asStateFlow()

    /** Page 1 and the next page share one job: a refresh drops a next page read off the old list. */
    private var job: Job? = null

    init {
        loadFirstPage()
    }

    fun onRefresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        loadFirstPage()
    }

    fun onRetry() {
        _uiState.update { it.copy(isLoading = true, error = null) }
        loadFirstPage()
    }

    fun onLoadMore() {
        val state = _uiState.value
        if (job?.isActive == true || !state.hasMore || state.loadMoreError != null) return
        fetch(page = state.page + 1)
    }

    fun onRetryLoadMore() {
        _uiState.update { it.copy(loadMoreError = null) }
        onLoadMore()
    }

    private fun loadFirstPage() {
        job?.cancel()
        _uiState.update { it.copy(loadMoreError = null, isLoadingMore = false) }
        fetch(page = 1)
    }

    private fun fetch(page: Int) {
        job = viewModelScope.launch {
            if (page > 1) _uiState.update { it.copy(isLoadingMore = true) }
            val result = getLoginHistory(page = page, limit = PAGE_SIZE).first { it !is Resource.Loading }
            _uiState.update { state ->
                when (result) {
                    is Resource.Success -> state.withPage(page, result.data ?: LoginHistoryPage(emptyList(), 0))
                    is Resource.Error -> {
                        val message = result.message ?: LOAD_ERROR
                        if (page == 1 && state.entries.isEmpty()) {
                            state.copy(error = message)
                        } else if (page == 1) {
                            // A failed refresh keeps the rows already on screen.
                            state
                        } else {
                            state.copy(loadMoreError = message)
                        }
                    }

                    else -> state
                }.copy(isLoading = false, isRefreshing = false, isLoadingMore = false)
            }
        }
    }

    private fun LoginHistoryUiState.withPage(page: Int, result: LoginHistoryPage): LoginHistoryUiState {
        // A row the server shifted onto the next page while the list was open is shown once.
        val merged = if (page == 1) result.entries else (entries + result.entries).distinctBy { it.id }
        return copy(
            entries = merged,
            // A page the server sent empty is the end, whatever the total said: asking again would
            // get the same. A page whose rows were all unreadable is not, so the next one is asked.
            total = if (result.fetched == 0) merged.size else result.total,
            page = page,
            error = null,
        )
    }

    private companion object {
        const val PAGE_SIZE = 20
        const val LOAD_ERROR = "Gagal memuat riwayat masuk"
    }
}

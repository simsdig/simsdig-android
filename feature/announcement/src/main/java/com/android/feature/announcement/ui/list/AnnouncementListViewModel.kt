package com.android.feature.announcement.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.announcement.domain.usecase.GetAnnouncementsUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Search runs client-side over the loaded pages: the API is page+limit only.
class AnnouncementListViewModel(
    private val getAnnouncementsUseCase: GetAnnouncementsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnnouncementListUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AnnouncementListEffect>()
    val effect = _effect.receiveAsFlow()

    private val pageSize = 15

    private var feedGeneration = 0

    init {
        loadAnnouncements(page = 1)
    }

    // A page still in flight belongs to the old generation and is dropped, so it can no longer hold loadMore back.
    // The pull asks the server, not the cache, or a post published a minute ago would not show. The rows,
    // `page` and `isEndReached` stay until the new first page lands: emptied here, every pull would show
    // Belum ada Pengumuman for as long as the request takes, and a pull offline would leave nothing.
    fun refresh() {
        feedGeneration++
        _uiState.update {
            it.copy(
                isRefreshing = true,
                isLoadingMore = false,
                loadMoreError = null,
            )
        }
        loadAnnouncements(page = 1, forceRefresh = true)
    }

    // `page` moves only when the next page lands, so a failed one is asked for again on the next scroll or
    // from its Coba lagi row. Held back during a refresh too, or page two could race the new page one.
    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || state.isRefreshing || state.isEndReached) return
        loadAnnouncements(page = state.page + 1)
    }

    fun selectAnnouncement(slug: String) {
        viewModelScope.launch {
            _effect.trySend(AnnouncementListEffect.NavigateToDetail(slug))
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun loadAnnouncements(page: Int, forceRefresh: Boolean = false) {
        val generation = feedGeneration
        viewModelScope.launch {
            getAnnouncementsUseCase(page = page, limit = pageSize, forceRefresh = forceRefresh).collect { resource ->
                if (generation != feedGeneration) return@collect
                when (resource) {
                    is Resource.Loading -> _uiState.update {
                        when {
                            page > 1 -> it.copy(isLoadingMore = true, loadMoreError = null)
                            !it.isRefreshing -> it.copy(isLoading = true)
                            else -> it
                        }
                    }
                    is Resource.Success -> {
                        val newList = resource.data ?: emptyList()
                        _uiState.update {
                            val loaded = if (page == 1) newList else it.announcements + newList
                            it.copy(
                                page = page,
                                firstPageLoads = if (page == 1) it.firstPageLoads + 1 else it.firstPageLoads,
                                pagesLanded = it.pagesLanded + 1,
                                isLoading = false,
                                isLoadingMore = false,
                                loadMoreError = null,
                                isRefreshing = false,
                                announcements = loaded.filter { item -> item.id.isNotBlank() }.distinctBy { item -> item.id },
                                isEndReached = newList.size < pageSize,
                                error = null
                            )
                        }
                    }
                    // A later page answers on its own row with Coba lagi, so a retry offline does not toast each time.
                    is Resource.Error -> {
                        val message = resource.message ?: "Gagal memuat pengumuman"
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isLoadingMore = false,
                                isRefreshing = false,
                                error = message,
                                loadMoreError = if (page > 1) message else null,
                            )
                        }
                        if (page == 1) _effect.trySend(AnnouncementListEffect.ShowToast(message))
                    }
                    else -> {}
                }
            }
        }
    }
}

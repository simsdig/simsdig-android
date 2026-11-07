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
        loadAnnouncements()
    }

    fun refresh() {
        feedGeneration++
        _uiState.update {
            it.copy(page = 1, announcements = emptyList(), isEndReached = false, isRefreshing = true)
        }
        loadAnnouncements()
    }

    fun loadMore() {
        if (!_uiState.value.isLoading && !_uiState.value.isEndReached) {
            _uiState.update { it.copy(page = it.page + 1) }
            loadAnnouncements()
        }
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

    private fun loadAnnouncements() {
        val generation = feedGeneration
        viewModelScope.launch {
            getAnnouncementsUseCase(page = _uiState.value.page, limit = pageSize).collect { resource ->
                if (generation != feedGeneration) return@collect
                when (resource) {
                    is Resource.Loading -> {
                        if (_uiState.value.page == 1 && !_uiState.value.isRefreshing) {
                            _uiState.update { it.copy(isLoading = true) }
                        }
                    }
                    is Resource.Success -> {
                        val newList = resource.data ?: emptyList()
                        _uiState.update {
                            val loaded = if (it.page == 1) newList else it.announcements + newList
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                announcements = loaded.filter { item -> item.id.isNotBlank() }.distinctBy { item -> item.id },
                                isEndReached = newList.size < pageSize,
                                error = null
                            )
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(isLoading = false, isRefreshing = false, error = resource.message)
                        }
                        _effect.trySend(
                            AnnouncementListEffect.ShowToast(resource.message ?: "Gagal memuat pengumuman")
                        )
                    }
                    else -> {}
                }
            }
        }
    }
}

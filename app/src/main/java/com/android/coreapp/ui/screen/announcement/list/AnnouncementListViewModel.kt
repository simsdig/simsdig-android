package com.android.coreapp.ui.screen.announcement.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.domain.common.Resource
import com.android.domain.usecase.announcement.GetAnnouncementsUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AnnouncementListViewModel(
    private val getAnnouncementsUseCase: GetAnnouncementsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnnouncementListUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AnnouncementListEffect>()
    val effect = _effect.receiveAsFlow()

    private var searchJob: Job? = null

    init {
        loadAnnouncements()
    }

    fun onEvent(event: AnnouncementListEvent) {
        when (event) {
            is AnnouncementListEvent.Refresh -> {
                _uiState.update { it.copy(page = 1, announcements = emptyList(), isEndReached = false, isRefreshing = true) }
                loadAnnouncements()
            }
            is AnnouncementListEvent.LoadMore -> {
                if (!_uiState.value.isLoading && !_uiState.value.isEndReached) {
                    _uiState.update { it.copy(page = it.page + 1) }
                    loadAnnouncements()
                }
            }
            is AnnouncementListEvent.SelectAnnouncement -> {
                viewModelScope.launch {
                    _effect.trySend(AnnouncementListEffect.NavigateToDetail(event.id))
                }
            }
            is AnnouncementListEvent.UpdateSearchQuery -> {
                _uiState.update { it.copy(searchQuery = event.query) }
                searchJob?.cancel()
                searchJob = viewModelScope.launch {
                    delay(500)
                    _uiState.update { it.copy(page = 1, announcements = emptyList(), isEndReached = false) }
                    loadAnnouncements()
                }
            }
            is AnnouncementListEvent.ClearError -> {
                _uiState.update { it.copy(error = null) }
            }
        }
    }

    private fun loadAnnouncements() {
        viewModelScope.launch {
            val perPage = 10
            val searchQuery = _uiState.value.searchQuery.ifBlank { null }
            
            getAnnouncementsUseCase(
                page = _uiState.value.page, 
                perPage = perPage, 
                search = searchQuery
            ).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        if (_uiState.value.page == 1 && !_uiState.value.isRefreshing) {
                            _uiState.update { it.copy(isLoading = true) }
                        }
                    }
                    is Resource.Success -> {
                        val currentList = _uiState.value.announcements
                        val newList = resource.data ?: emptyList()
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                announcements = if (it.page == 1) newList else currentList + newList,
                                isEndReached = newList.size < perPage,
                                error = null
                            )
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                error = resource.message
                            )
                        }
                        _effect.trySend(AnnouncementListEffect.ShowToast(resource.message ?: "Gagal memuat pengumuman"))
                    }
                    else -> {}
                }
            }
        }
    }
}
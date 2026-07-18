package com.android.feature.letter.ui.list

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.letter.domain.usecase.GetUserLettersUseCase
import com.android.feature.letter.ui.LetterUiMapper
import com.android.feature.letter.ui.components.LetterStatus
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LetterListViewModel(
    private val getUserLettersUseCase: GetUserLettersUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LetterListUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LetterListEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        loadLetters()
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

    fun refresh() = loadLetters(isRefresh = true)

    fun navigateBack() = sendEffect(LetterListEffect.NavigateBack)

    fun navigateToCreate() = sendEffect(LetterListEffect.NavigateToCreate)

    fun navigateToDetail(letterId: String) = sendEffect(LetterListEffect.NavigateToDetail(letterId))

    private fun loadLetters(isRefresh: Boolean = false) {
        viewModelScope.launch {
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

            val matchesFilter = when (state.selectedFilter) {
                "Menunggu" -> letter.status == LetterStatus.PENDING
                "Diproses" -> letter.status == LetterStatus.PROCESS
                "Disetujui" -> letter.status == LetterStatus.APPROVED
                "Ditolak" -> letter.status == LetterStatus.REJECTED
                "Revisi" -> letter.status == LetterStatus.REVISION
                "Dibatalkan" -> letter.status == LetterStatus.CANCELLED
                else -> true
            }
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

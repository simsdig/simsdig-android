package com.android.coreapp.ui.screen.letter.list

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.coreapp.ui.screen.letter.components.LetterItemData
import com.android.coreapp.ui.screen.letter.components.LetterStatus
import com.android.coreapp.ui.screen.letter.components.LetterType
import com.android.domain.common.Resource
import com.android.domain.model.letter.Letter
import com.android.domain.usecase.letter.GetUserLettersUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class LetterListViewModel(
    private val getUserLettersUseCase: GetUserLettersUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LetterListState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LetterListEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        loadLetters()
    }

    fun onEvent(event: LetterListEvent) {
        when (event) {
            is LetterListEvent.UpdateSearchQuery -> {
                _uiState.update { it.copy(searchQuery = event.query) }
                filterLetters()
            }
            is LetterListEvent.SelectFilter -> {
                _uiState.update { it.copy(selectedFilter = event.filter, isFilterMenuExpanded = false) }
                filterLetters()
            }
            is LetterListEvent.ToggleFilterMenu -> {
                _uiState.update { it.copy(isFilterMenuExpanded = event.isExpanded) }
            }
            is LetterListEvent.Refresh -> {
                loadLetters(isRefresh = true)
            }
            is LetterListEvent.NavigateBack -> {
                sendEffect(LetterListEffect.NavigateBack)
            }
            is LetterListEvent.NavigateToCreate -> {
                sendEffect(LetterListEffect.NavigateToCreate)
            }
            is LetterListEvent.NavigateToDetail -> {
                sendEffect(LetterListEffect.NavigateToDetail(event.letterId))
            }
        }
    }

    private fun loadLetters(isRefresh: Boolean = false) {
        viewModelScope.launch {
            getUserLettersUseCase().collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        if (isRefresh) {
                            _uiState.update { it.copy(isRefreshing = true) }
                        } else {
                            _uiState.update { it.copy(isLoading = true) }
                        }
                    }
                    is Resource.Success -> {
                        val letterList = resource.data?.map { mapToUiModel(it) } ?: emptyList()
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

    private fun mapToUiModel(letter: Letter): LetterItemData {
        val createdAtMillis = parseIsoToMillis(letter.createdAt)
        return LetterItemData(
            id = letter.id ?: "",
            title = letter.subject ?: "Tanpa Judul",
            description = letter.reason ?: "-",
            createdAt = createdAtMillis,
            formattedDate = formatDate(createdAtMillis),
            status = mapStatus(letter.status),
            letterType = mapType(letter.letterType),
            reviewerName = letter.reviewer
        )
    }

    private fun mapStatus(status: String?): LetterStatus {
        return when (status?.uppercase()) {
            "PENDING" -> LetterStatus.PENDING
            "PROCESS" -> LetterStatus.PROCESS
            "APPROVED" -> LetterStatus.APPROVED
            "REJECTED" -> LetterStatus.REJECTED
            "REVISION" -> LetterStatus.REVISION
            "CANCELLED" -> LetterStatus.CANCELLED
            else -> LetterStatus.PENDING
        }
    }

    private fun mapType(type: String?): LetterType {
        return when (type?.uppercase()) {
            "EXIT_PERMIT" -> LetterType.EXIT_PERMIT
            "DISPENSATION" -> LetterType.DISPENSATION
            "RECOMMENDATION" -> LetterType.RECOMMENDATION
            "DUTY_ASSIGNMENT" -> LetterType.DUTY_ASSIGNMENT
            "ACTIVE_STUDENT" -> LetterType.ACTIVE_STUDENT
            else -> LetterType.CUSTOM
        }
    }

    private fun parseIsoToMillis(isoDate: String?): Long {
        if (isoDate.isNullOrBlank()) return System.currentTimeMillis()
        return try {
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
            format.timeZone = TimeZone.getTimeZone("UTC")
            format.parse(isoDate)?.time ?: System.currentTimeMillis()
        } catch (e: Exception) {
            try {
                // Fallback for simple date
                val simpleFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                simpleFormat.parse(isoDate)?.time ?: System.currentTimeMillis()
            } catch (e2: Exception) {
                System.currentTimeMillis()
            }
        }
    }

    private fun formatDate(millis: Long): String {
        val format = SimpleDateFormat("d MMM yyyy", Locale("id", "ID"))
        return format.format(millis)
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
            _effect.send(effect)
        }
    }
}

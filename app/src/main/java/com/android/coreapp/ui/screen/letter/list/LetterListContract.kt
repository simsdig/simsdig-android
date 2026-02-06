package com.android.coreapp.ui.screen.letter.list

import com.android.coreapp.ui.screen.letter.components.LetterItemData

data class LetterListUiState(
    val isLoading: Boolean = false,
    val letterList: List<LetterItemData> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: String = "Semua",
    val isFilterExpanded: Boolean = false,
    val error: String? = null
) {
    val filteredList: List<LetterItemData>
        get() = letterList.filter { letter ->
            val matchesSearch = letter.title.contains(searchQuery, ignoreCase = true) ||
                    letter.description.contains(searchQuery, ignoreCase = true)
            // Note: Filter logic usually belongs in VM or UseCase, but for simple UI state derived props it's okay.
            // However, sticking to Clean Arch, VM should calculate this or UseCase. 
            // I'll keep the raw list and filter parameters here, and let VM do the filtering exposure or UI do it if it's purely UI state.
            // For now, I'll leave the raw state here and let VM expose a "displayList".
            // Actually, to keep it simple and consistent with previous refactor, I will filter in ViewModel and expose `displayList`.
            true
        }
}

data class LetterListState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val letters: List<LetterItemData> = emptyList(),
    val filteredLetters: List<LetterItemData> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: String = "Semua",
    val filterOptions: List<String> = listOf("Semua", "Menunggu", "Diproses", "Disetujui", "Ditolak", "Revisi", "Dibatalkan"),
    val isFilterMenuExpanded: Boolean = false,
    val error: String? = null
)

sealed interface LetterListEvent {
    data class UpdateSearchQuery(val query: String) : LetterListEvent
    data class SelectFilter(val filter: String) : LetterListEvent
    data class ToggleFilterMenu(val isExpanded: Boolean) : LetterListEvent
    data object Refresh : LetterListEvent
    data object NavigateBack : LetterListEvent
    data object NavigateToCreate : LetterListEvent
    data class NavigateToDetail(val letterId: String) : LetterListEvent
}

sealed interface LetterListEffect {
    data class ShowToast(val message: String) : LetterListEffect
    data object NavigateBack : LetterListEffect
    data object NavigateToCreate : LetterListEffect
    data class NavigateToDetail(val letterId: String) : LetterListEffect
}

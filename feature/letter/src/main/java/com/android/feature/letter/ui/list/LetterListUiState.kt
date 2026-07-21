package com.android.feature.letter.ui.list

import com.android.feature.letter.ui.components.LetterItemData

data class LetterListUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val letters: List<LetterItemData> = emptyList(),
    val filteredLetters: List<LetterItemData> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: String = "Semua",
    val filterOptions: List<String> = listOf("Semua", "Menunggu", "Diproses", "Disetujui", "Ditolak", "Revisi", "Dibatalkan"),
    val isFilterMenuExpanded: Boolean = false,
    val canCreateLetter: Boolean = false,
    val error: String? = null
)

sealed interface LetterListEffect {
    data class ShowToast(val message: String) : LetterListEffect
    data object NavigateBack : LetterListEffect
    data object NavigateToCreate : LetterListEffect
    data class NavigateToDetail(val letterId: String) : LetterListEffect
}

package com.android.coreapp.ui.screen.letter.detail

import com.android.domain.model.letter.LetterDetail

data class LetterDetailUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val letter: LetterDetail? = null,
    val error: String? = null
)

sealed interface LetterDetailEvent {
    data class LoadDetail(val id: String) : LetterDetailEvent
    data object Refresh : LetterDetailEvent
    data object NavigateBack : LetterDetailEvent
    data class NavigateToRevise(val id: String) : LetterDetailEvent
}

sealed interface LetterDetailEffect {
    data class ShowToast(val message: String) : LetterDetailEffect
    data object NavigateBack : LetterDetailEffect
    data class NavigateToRevise(val id: String) : LetterDetailEffect
}

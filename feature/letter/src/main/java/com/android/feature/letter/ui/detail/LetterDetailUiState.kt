package com.android.feature.letter.ui.detail

import com.android.feature.letter.domain.model.LetterDetail

data class LetterDetailUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val letter: LetterDetail? = null,
    val error: String? = null
)

sealed interface LetterDetailEffect {
    data class ShowToast(val message: String) : LetterDetailEffect
    data object NavigateBack : LetterDetailEffect
    data class NavigateToRevise(val id: String) : LetterDetailEffect
}

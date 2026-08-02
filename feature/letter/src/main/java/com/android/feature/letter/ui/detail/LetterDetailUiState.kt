package com.android.feature.letter.ui.detail

import com.android.feature.letter.domain.model.LetterDetail

data class LetterDetailUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val letter: LetterDetail? = null,
    val error: String? = null,
    /** `manage:letter` — the reviewer grant that also permits deletion (CR-583/CR-584). */
    val canDeleteLetter: Boolean = false,
    val isDeleteDialogVisible: Boolean = false,
    val isDeleting: Boolean = false
)

sealed interface LetterDetailEffect {
    data class ShowToast(val message: String) : LetterDetailEffect
    data object NavigateBack : LetterDetailEffect
    data class NavigateToRevise(val id: String) : LetterDetailEffect
    /** The letter is gone — leave the detail screen and tell the list to reload. */
    data object LetterDeleted : LetterDetailEffect
}

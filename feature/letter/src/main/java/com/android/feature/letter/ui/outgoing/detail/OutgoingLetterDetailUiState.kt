package com.android.feature.letter.ui.outgoing.detail

import com.android.feature.letter.domain.model.outgoing.OutgoingLetterDetail
import com.android.feature.letter.domain.model.outgoing.OutgoingVersion

data class OutgoingLetterDetailUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val detail: OutgoingLetterDetail? = null,
    /** The version whose body the sheet shows. */
    val selectedVersion: OutgoingVersion? = null,
)

sealed interface OutgoingLetterDetailEffect {
    data class ShowToast(val message: String, val isError: Boolean = true) : OutgoingLetterDetailEffect
    data object NavigateBack : OutgoingLetterDetailEffect
}

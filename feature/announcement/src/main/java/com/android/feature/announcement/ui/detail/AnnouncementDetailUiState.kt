package com.android.feature.announcement.ui.detail

import com.android.feature.announcement.domain.model.AnnouncementDetail

data class AnnouncementDetailUiState(
    val isLoading: Boolean = false,
    val announcement: AnnouncementDetail? = null,
    val error: String? = null,
    val isNotFound: Boolean = false
)

sealed interface AnnouncementDetailEffect {
    data class ShowToast(val message: String) : AnnouncementDetailEffect
    data object NavigateBack : AnnouncementDetailEffect
}

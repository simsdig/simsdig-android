package com.android.coreapp.ui.screen.announcement.detail

import com.android.domain.model.announcement.Announcement

data class AnnouncementDetailUiState(
    val isLoading: Boolean = false,
    val announcement: Announcement? = null,
    val error: String? = null
)

sealed interface AnnouncementDetailEvent {
    data class LoadDetail(val id: Int) : AnnouncementDetailEvent
    data object NavigateBack : AnnouncementDetailEvent
    data object ClearError : AnnouncementDetailEvent
}

sealed interface AnnouncementDetailEffect {
    data class ShowToast(val message: String) : AnnouncementDetailEffect
    data object NavigateBack : AnnouncementDetailEffect
}

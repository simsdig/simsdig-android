package com.android.coreapp.ui.screen.announcement.list

import com.android.domain.model.announcement.Announcement

data class AnnouncementListUiState(
    val isLoading: Boolean = false,
    val announcements: List<Announcement> = emptyList(),
    val searchQuery: String = "",
    val error: String? = null,
    val isRefreshing: Boolean = false,
    val page: Int = 1,
    val isEndReached: Boolean = false
)

sealed interface AnnouncementListEvent {
    data object Refresh : AnnouncementListEvent
    data object LoadMore : AnnouncementListEvent
    data class SelectAnnouncement(val id: Int) : AnnouncementListEvent
    data class UpdateSearchQuery(val query: String) : AnnouncementListEvent
    data object ClearError : AnnouncementListEvent
}

sealed interface AnnouncementListEffect {
    data class ShowToast(val message: String) : AnnouncementListEffect
    data class NavigateToDetail(val id: Int) : AnnouncementListEffect
}

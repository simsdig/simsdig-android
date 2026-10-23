package com.android.feature.announcement.ui.list

import com.android.feature.announcement.domain.model.Announcement

data class AnnouncementListUiState(
    val isLoading: Boolean = false,
    val announcements: List<Announcement> = emptyList(),
    val searchQuery: String = "",
    val error: String? = null,
    val isRefreshing: Boolean = false,
    val page: Int = 1,
    val isEndReached: Boolean = false
) {
    val isFiltering: Boolean
        get() = searchQuery.isNotBlank()

    val pinned: List<Announcement>
        get() = if (isFiltering) emptyList() else announcements.filter { it.pinned }

    private val filtered: List<Announcement>
        get() = announcements.filter { item ->
            searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.excerpt.contains(searchQuery, ignoreCase = true)
        }

    val feedAnnouncements: List<Announcement>
        get() = if (isFiltering) filtered else filtered.filter { !it.pinned }
}

sealed interface AnnouncementListEffect {
    data class ShowToast(val message: String) : AnnouncementListEffect
    data class NavigateToDetail(val slug: String) : AnnouncementListEffect
}

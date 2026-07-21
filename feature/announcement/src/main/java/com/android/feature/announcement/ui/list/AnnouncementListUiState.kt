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
    /** True when a search term is active. */
    val isFiltering: Boolean
        get() = searchQuery.isNotBlank()

    /** Pinned items highlighted at the top — hidden while filtering. */
    val pinned: List<Announcement>
        get() = if (isFiltering) emptyList() else announcements.filter { it.pinned }

    /** Items matching the active search (client-side). */
    private val filtered: List<Announcement>
        get() = announcements.filter { item ->
            searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.excerpt.contains(searchQuery, ignoreCase = true)
        }

    /** The main feed list. Excludes pinned items when the pinned section is shown. */
    val feedAnnouncements: List<Announcement>
        get() = if (isFiltering) filtered else filtered.filter { !it.pinned }
}

sealed interface AnnouncementListEffect {
    data class ShowToast(val message: String) : AnnouncementListEffect
    data class NavigateToDetail(val slug: String) : AnnouncementListEffect
}

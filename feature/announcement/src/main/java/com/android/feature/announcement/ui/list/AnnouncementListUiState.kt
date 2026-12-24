package com.android.feature.announcement.ui.list

import com.android.feature.announcement.domain.model.Announcement

data class AnnouncementListUiState(
    val isLoading: Boolean = false,
    val announcements: List<Announcement> = emptyList(),
    val searchQuery: String = "",
    val error: String? = null,
    val isRefreshing: Boolean = false,
    // A page after the first in flight. `isLoading` stays the first page's, which owns the full-screen spinner.
    val isLoadingMore: Boolean = false,
    // Why the last page after the first failed. Shown at the end of the list with Coba lagi.
    val loadMoreError: String? = null,
    // The last page that landed, not the one being asked for.
    val page: Int = 1,
    // Counts first pages that landed. The list keeps its place by the top row's key, so posts a refresh
    // brings in above that row stay off screen unless the list goes back to the top when this moves.
    val firstPageLoads: Int = 0,
    // Counts every page that landed. Load-more re-arms on it, since the search box can hide every row a
    // page brings and the shared ids are dropped, so the row count may not move.
    val pagesLanded: Int = 0,
    val isEndReached: Boolean = false
) {
    // Why the feed is empty when it could not be read. A search without a match is no failure.
    val loadError: String?
        get() = error?.takeIf { !isLoading && announcements.isEmpty() }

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

    val isBusy: Boolean
        get() = isLoading || isLoadingMore || isRefreshing

    // The list items up to the last feed row: Disematkan, its row and Terbaru sit above the feed.
    val listRowCount: Int
        get() {
            val feed = feedAnnouncements.size
            val headers = if (pinned.isNotEmpty()) 2 + (if (feed > 0) 1 else 0) else 0
            return headers + feed
        }
}

sealed interface AnnouncementListEffect {
    data class ShowToast(val message: String) : AnnouncementListEffect
    data class NavigateToDetail(val slug: String) : AnnouncementListEffect
}

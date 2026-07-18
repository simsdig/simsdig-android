package com.android.feature.announcement.ui.list

import com.android.feature.announcement.domain.model.Announcement
import com.android.feature.announcement.domain.model.PostCategory

data class AnnouncementListUiState(
    val isLoading: Boolean = false,
    val announcements: List<Announcement> = emptyList(),
    val searchQuery: String = "",
    val selectedCategorySlug: String? = null,
    val error: String? = null,
    val isRefreshing: Boolean = false,
    val page: Int = 1,
    val isEndReached: Boolean = false
) {
    /** True when a search term or a category filter is active. */
    val isFiltering: Boolean
        get() = searchQuery.isNotBlank() || selectedCategorySlug != null

    /** Distinct categories present in the loaded items (client-side, over loaded pages). */
    val categories: List<PostCategory>
        get() = announcements.mapNotNull { it.category }.distinctBy { it.slug }

    /** Pinned items highlighted at the top — hidden while filtering. */
    val pinned: List<Announcement>
        get() = if (isFiltering) emptyList() else announcements.filter { it.pinned }

    /** Items matching the active search + category filter (client-side). */
    private val filtered: List<Announcement>
        get() = announcements.filter { item ->
            val matchesSearch = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.excerpt.contains(searchQuery, ignoreCase = true)
            val matchesCategory = selectedCategorySlug == null ||
                item.category?.slug == selectedCategorySlug
            matchesSearch && matchesCategory
        }

    /** The main feed list. Excludes pinned items when the pinned section is shown. */
    val feedAnnouncements: List<Announcement>
        get() = if (isFiltering) filtered else filtered.filter { !it.pinned }
}

sealed interface AnnouncementListEffect {
    data class ShowToast(val message: String) : AnnouncementListEffect
    data class NavigateToDetail(val slug: String) : AnnouncementListEffect
}

package com.android.feature.announcement.ui.detail

/** What the detail screen was opened with: a card carries the slug, a notification only the post id. */
sealed interface AnnouncementRef {
    data class Slug(val value: String) : AnnouncementRef
    data class Id(val value: String) : AnnouncementRef
}

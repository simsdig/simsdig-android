package com.android.feature.announcement.navigation

object AnnouncementRoutes {
    const val ARG_SLUG = "slug"

    const val DETAIL = "announcement/detail/{$ARG_SLUG}"

    fun detail(slug: String) = "announcement/detail/$slug"
}

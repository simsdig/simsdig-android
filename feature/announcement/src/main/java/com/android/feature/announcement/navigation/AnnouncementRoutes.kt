package com.android.feature.announcement.navigation

/**
 * Public navigation surface of the announcement feature. :app consumes [announcementNavGraph] for
 * the full-screen detail destination, and [AnnouncementListTabRoute] for the "Info" bottom-tab
 * content, without referencing any internal screen/ViewModel.
 *
 * The list is the bottom-tab root and stays on :app's `Screen.AnnouncementList` ("announcement/list")
 * route inside the nested tab NavHost; only the detail drill-down lives on the outer graph.
 */
object AnnouncementRoutes {
    const val ARG_SLUG = "slug"

    const val DETAIL = "announcement/detail/{$ARG_SLUG}"

    fun detail(slug: String) = "announcement/detail/$slug"
}

package com.android.feature.announcement.navigation

object AnnouncementRoutes {
    const val ARG_SLUG = "slug"

    const val ARG_POST_ID = "postId"

    const val DETAIL = "announcement/detail/{$ARG_SLUG}"

    const val DETAIL_BY_ID = "announcement/post/{$ARG_POST_ID}"

    fun detail(slug: String) = "announcement/detail/$slug"

    fun detailById(postId: String) = "announcement/post/$postId"
}

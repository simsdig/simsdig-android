package com.android.feature.extracurricular.navigation

object ExtracurricularRoutes {
    const val ARG_SLUG = "slug"

    const val ARG_ID = "id"

    const val LIST = "extracurricular/list"
    const val DETAIL = "extracurricular/detail/{$ARG_SLUG}?$ARG_ID={$ARG_ID}"

    const val MANAGE = "extracurricular/manage/{$ARG_ID}"

    fun detail(slug: String, id: String? = null) =
        "extracurricular/detail/$slug" + if (id.isNullOrBlank()) "" else "?$ARG_ID=$id"

    fun manage(id: String) = "extracurricular/manage/$id"
}

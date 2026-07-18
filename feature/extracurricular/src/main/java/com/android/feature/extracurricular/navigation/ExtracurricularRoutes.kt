package com.android.feature.extracurricular.navigation

object ExtracurricularRoutes {
    const val ARG_SLUG = "slug"

    const val LIST = "extracurricular/list"
    const val DETAIL = "extracurricular/detail/{$ARG_SLUG}"

    fun detail(slug: String) = "extracurricular/detail/$slug"
}

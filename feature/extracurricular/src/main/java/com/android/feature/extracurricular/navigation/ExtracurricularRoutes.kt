package com.android.feature.extracurricular.navigation

object ExtracurricularRoutes {
    const val ARG_SLUG = "slug"

    /**
     * The club's id, carried alongside the slug because this screen has two readers served by two
     * routes: a student reads `api/extracurriculars/browse/{slug}`, while an advisor is refused
     * there and reads `api/extracurriculars/{id}`. Optional — the slug alone still opens the screen
     * for the student it was written for.
     */
    const val ARG_ID = "id"

    const val LIST = "extracurricular/list"
    const val DETAIL = "extracurricular/detail/{$ARG_SLUG}?$ARG_ID={$ARG_ID}"

    /** The pembina's console. Keyed by id alone: every route behind it is addressed by id. */
    const val MANAGE = "extracurricular/manage/{$ARG_ID}"

    fun detail(slug: String, id: String? = null) =
        "extracurricular/detail/$slug" + if (id.isNullOrBlank()) "" else "?$ARG_ID=$id"

    fun manage(id: String) = "extracurricular/manage/$id"
}

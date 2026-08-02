package com.android.feature.directory.navigation

import com.android.feature.directory.domain.model.DirectoryKind

/**
 * One list route parameterised by kind. Three distinct route strings means three distinct back
 * stack entries, so each tile keeps its own ViewModel, scroll position and filters.
 */
object DirectoryRoutes {
    const val ARG_KIND = "kind"
    const val ARG_PROFILE_ID = "profileId"
    const val ARG_USER_ID = "userId"

    const val LIST = "directory/list/{$ARG_KIND}"

    /**
     * Both ids travel in the route: the profile id addresses the role-scoped detail endpoint, the
     * user id addresses `GET /api/users/{userId}` and every write in AND-76/AND-77.
     */
    const val DETAIL = "directory/detail/{$ARG_KIND}/{$ARG_PROFILE_ID}/{$ARG_USER_ID}"

    /** Same two ids as the detail route: the form reads through one and writes through the other. */
    const val EDIT = "directory/edit/{$ARG_KIND}/{$ARG_PROFILE_ID}/{$ARG_USER_ID}"

    fun list(kind: DirectoryKind) = "directory/list/${kind.name}"

    fun detail(kind: DirectoryKind, profileId: String, userId: String) =
        "directory/detail/${kind.name}/$profileId/$userId"

    fun edit(kind: DirectoryKind, profileId: String, userId: String) =
        "directory/edit/${kind.name}/$profileId/$userId"

    /** Route constants mirrored by `:app` `Screen` so the Beranda tiles can point at them. */
    val STUDENT_LIST = list(DirectoryKind.STUDENT)
    val TEACHER_LIST = list(DirectoryKind.TEACHER)
    val STAFF_LIST = list(DirectoryKind.STAFF)
}

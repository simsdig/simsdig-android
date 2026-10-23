package com.android.feature.directory.navigation

import com.android.feature.directory.domain.model.DirectoryKind

object DirectoryRoutes {
    const val ARG_KIND = "kind"
    const val ARG_PROFILE_ID = "profileId"
    const val ARG_USER_ID = "userId"

    const val LIST = "directory/list/{$ARG_KIND}"

    const val DETAIL = "directory/detail/{$ARG_KIND}/{$ARG_PROFILE_ID}/{$ARG_USER_ID}"

    const val EDIT = "directory/edit/{$ARG_KIND}/{$ARG_PROFILE_ID}/{$ARG_USER_ID}"

    fun list(kind: DirectoryKind) = "directory/list/${kind.name}"

    fun detail(kind: DirectoryKind, profileId: String, userId: String) =
        "directory/detail/${kind.name}/$profileId/$userId"

    fun edit(kind: DirectoryKind, profileId: String, userId: String) =
        "directory/edit/${kind.name}/$profileId/$userId"

    val STUDENT_LIST = list(DirectoryKind.STUDENT)
    val TEACHER_LIST = list(DirectoryKind.TEACHER)
    val STAFF_LIST = list(DirectoryKind.STAFF)
}

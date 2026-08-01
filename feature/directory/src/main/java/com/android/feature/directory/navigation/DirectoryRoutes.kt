package com.android.feature.directory.navigation

import com.android.feature.directory.domain.model.DirectoryKind

/**
 * One list route parameterised by kind. Three distinct route strings means three distinct back
 * stack entries, so each tile keeps its own ViewModel, scroll position and filters.
 */
object DirectoryRoutes {
    const val ARG_KIND = "kind"

    const val LIST = "directory/list/{$ARG_KIND}"

    fun list(kind: DirectoryKind) = "directory/list/${kind.name}"

    /** Route constants mirrored by `:app` `Screen` so the Beranda tiles can point at them. */
    val STUDENT_LIST = list(DirectoryKind.STUDENT)
    val TEACHER_LIST = list(DirectoryKind.TEACHER)
    val STAFF_LIST = list(DirectoryKind.STAFF)
}

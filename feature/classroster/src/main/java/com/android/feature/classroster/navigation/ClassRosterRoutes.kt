package com.android.feature.classroster.navigation

object ClassRosterRoutes {
    const val ARG_CLASS_ID = "classId"

    const val LIST = "class-roster/list"
    const val DETAIL = "class-roster/detail/{$ARG_CLASS_ID}"

    fun detail(classId: String) = "class-roster/detail/$classId"
}

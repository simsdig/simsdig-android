package com.android.feature.violation.navigation

object ViolationRoutes {

    const val ARG_VIOLATION_ID = "violationId"

    const val LIST = "violation_list"
    const val CREATE = "violation_create"

    const val DETAIL = "violation_detail/{$ARG_VIOLATION_ID}"

    fun detail(violationId: String) = "violation_detail/$violationId"
}

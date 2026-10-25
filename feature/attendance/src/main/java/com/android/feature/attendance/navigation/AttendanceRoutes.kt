package com.android.feature.attendance.navigation

object AttendanceRoutes {
    const val MAIN = "attendance"
    const val HISTORY = "attendance/history"

    internal const val DATE_ARG = "date"

    internal const val HISTORY_DETAIL = "attendance/history/{$DATE_ARG}"

    internal fun historyDetail(date: String) = "attendance/history/$date"

    internal const val REFRESH_KEY = "refresh"
}

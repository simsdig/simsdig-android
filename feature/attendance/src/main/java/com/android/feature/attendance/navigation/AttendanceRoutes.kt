package com.android.feature.attendance.navigation

/**
 * Public navigation surface of the attendance feature. :app consumes [attendanceNavGraph], which
 * registers the full-screen destinations, without referencing any internal screen/ViewModel.
 *
 * Route strings are kept identical to the legacy :app `Screen.Attendance*` ("attendance",
 * "attendance/history") so existing callers (Home tile, profile menu) keep working.
 */
object AttendanceRoutes {
    const val MAIN = "attendance"
    const val HISTORY = "attendance/history"

    internal const val DATE_ARG = "date"

    /** One day of the history (SG-127), opened from its row. */
    internal const val HISTORY_DETAIL = "attendance/history/{$DATE_ARG}"

    internal fun historyDetail(date: String) = "attendance/history/$date"

    /** Set on the Presensi entry's saved state by a screen whose change it has to re-read. */
    internal const val REFRESH_KEY = "refresh"
}

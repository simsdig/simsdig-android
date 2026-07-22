package com.android.feature.attendance.navigation

/**
 * Public navigation surface of the attendance feature. :app consumes [attendanceNavGraph], which
 * registers both full-screen destinations, without referencing any internal screen/ViewModel.
 *
 * Route strings are kept identical to the legacy :app `Screen.Attendance*` ("attendance",
 * "attendance/history") so existing callers (bottom-bar QR button, profile menu) keep working.
 */
object AttendanceRoutes {
    const val MAIN = "attendance"
    const val HISTORY = "attendance/history"
    const val SESSION_SCAN = "attendance/session/scan"
}

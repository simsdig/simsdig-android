package com.android.feature.attendance.navigation

/**
 * Public navigation surface of the attendance feature. :app consumes [attendanceNavGraph], which
 * registers both full-screen destinations, without referencing any internal screen/ViewModel.
 *
 * Route strings are kept identical to the legacy :app `Screen.Attendance*` ("attendance",
 * "attendance/history") so existing callers (Home tile, profile menu) keep working.
 */
object AttendanceRoutes {
    const val MAIN = "attendance"
    const val HISTORY = "attendance/history"

    /** Filing Izin, Sakit, Dinas Luar or Cuti, and cancelling an own filing (SG-108). */
    const val SUBMISSION = "attendance/submission"

    /** Set on the Presensi entry's saved state by a screen whose change it has to re-read. */
    internal const val REFRESH_KEY = "refresh"
}

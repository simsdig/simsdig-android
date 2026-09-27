package com.android.feature.attendance.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.android.feature.attendance.ui.AttendanceScreen
import com.android.feature.attendance.ui.history.AttendanceHistoryScreen
import com.android.feature.attendance.ui.submission.AttendanceSubmissionScreen

/**
 * Registers the attendance full-screen destinations on :app's OUTER NavHost: the daily GPS
 * clock-in screen, its history, and the screen for filing Izin, Sakit, Dinas Luar or Cuti. Attendance is NOT a bottom tab — both live on the outer graph.
 * The Home "Presensi" tile pushes [AttendanceRoutes.MAIN] (also reachable from the profile menu's
 * "Riwayat presensi" -> [AttendanceRoutes.HISTORY]).
 *
 * The per-subject QR attendance screen (AND-36/CR-225) was removed in AND-68: Core deleted the
 * attendance-sessions API family behind it in CR-541 with no replacement.
 *
 * Transitions are inherited from the outer NavHost (see :app NavigationGraph).
 */
fun NavGraphBuilder.attendanceNavGraph(navController: NavController) {
    composable(route = AttendanceRoutes.MAIN) {
        AttendanceScreen(navController = navController)
    }

    composable(route = AttendanceRoutes.HISTORY) {
        AttendanceHistoryScreen(navController = navController)
    }

    composable(route = AttendanceRoutes.SUBMISSION) {
        AttendanceSubmissionScreen(navController = navController)
    }
}

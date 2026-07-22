package com.android.feature.attendance.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.android.feature.attendance.ui.AttendanceScreen
import com.android.feature.attendance.ui.history.AttendanceHistoryScreen
import com.android.feature.attendance.ui.scan.AttendanceScanScreen

/**
 * Registers the attendance full-screen destinations on :app's OUTER NavHost: the daily GPS
 * clock-in screen, its history, and the lesson-attendance QR scanner. Attendance is NOT a bottom
 * tab — all three live on the outer graph. The Home "Presensi" tile pushes [AttendanceRoutes.MAIN]
 * (also reachable from the profile menu's "Riwayat presensi" -> [AttendanceRoutes.HISTORY]); the
 * bottom-bar QR button pushes [AttendanceRoutes.SESSION_SCAN].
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

    composable(route = AttendanceRoutes.SESSION_SCAN) {
        AttendanceScanScreen(navController = navController)
    }
}

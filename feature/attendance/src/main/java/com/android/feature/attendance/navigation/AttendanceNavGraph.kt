package com.android.feature.attendance.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.attendance.ui.AttendanceScreen
import com.android.feature.attendance.ui.history.AttendanceHistoryDetailScreen
import com.android.feature.attendance.ui.history.AttendanceHistoryScreen

/**
 * Registers the attendance full-screen destinations on :app's OUTER NavHost: the daily punch screen,
 * its history, and one day of that history. Attendance is NOT a bottom tab. The Home "Presensi" tile
 * pushes [AttendanceRoutes.MAIN] (also reachable from the profile menu's "Riwayat presensi" ->
 * [AttendanceRoutes.HISTORY]).
 *
 * Filing Izin, Sakit, Dinas Luar or Cuti used to be a screen of its own; since SG-127 it is the
 * "Tidak bisa hadir" sheet over the punch screen, as the design draws it.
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

    composable(
        route = AttendanceRoutes.HISTORY_DETAIL,
        arguments = listOf(navArgument(AttendanceRoutes.DATE_ARG) { type = NavType.StringType })
    ) {
        AttendanceHistoryDetailScreen(navController = navController)
    }
}

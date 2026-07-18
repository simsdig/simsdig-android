package com.android.feature.attendance.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.android.feature.attendance.ui.AttendanceScreen
import com.android.feature.attendance.ui.history.AttendanceHistoryScreen

/**
 * Registers the attendance full-screen destinations on :app's OUTER NavHost: the main presence
 * screen and its history. Attendance is NOT a bottom tab — both live on the outer graph. The
 * bottom-bar QR button and the profile menu push [AttendanceRoutes.MAIN]; the main screen's
 * "Riwayat presensi" link opens [AttendanceRoutes.HISTORY].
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
}

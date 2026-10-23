package com.android.feature.attendance.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.attendance.ui.AttendanceScreen
import com.android.feature.attendance.ui.history.AttendanceHistoryDetailScreen
import com.android.feature.attendance.ui.history.AttendanceHistoryScreen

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

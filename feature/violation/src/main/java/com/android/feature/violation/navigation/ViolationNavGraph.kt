package com.android.feature.violation.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.violation.ui.create.ViolationCreateScreen
import com.android.feature.violation.ui.detail.ViolationDetailScreen
import com.android.feature.violation.ui.list.ViolationListScreen
import com.android.feature.violation.ui.points.ViolationPointsScreen
import com.android.feature.violation.ui.student.ViolationStudentScreen

fun NavGraphBuilder.violationNavGraph(navController: NavHostController) {
    composable(route = ViolationRoutes.LIST) { backStackEntry ->
        ViolationListScreen(navController = navController, backStackEntry = backStackEntry)
    }

    composable(route = ViolationRoutes.CREATE) {
        ViolationCreateScreen(navController = navController)
    }

    composable(
        route = ViolationRoutes.DETAIL,
        arguments = listOf(navArgument(ViolationRoutes.ARG_VIOLATION_ID) { type = NavType.StringType })
    ) {
        ViolationDetailScreen(navController = navController)
    }

    composable(route = ViolationRoutes.POINTS) { backStackEntry ->
        ViolationPointsScreen(navController = navController, backStackEntry = backStackEntry)
    }

    composable(
        route = ViolationRoutes.STUDENT,
        arguments = listOf(navArgument(ViolationRoutes.ARG_STUDENT_ID) { type = NavType.StringType })
    ) { backStackEntry ->
        ViolationStudentScreen(navController = navController, backStackEntry = backStackEntry)
    }
}

package com.android.feature.violation.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.violation.ui.create.ViolationCreateScreen
import com.android.feature.violation.ui.detail.ViolationDetailScreen
import com.android.feature.violation.ui.list.ViolationListScreen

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
}

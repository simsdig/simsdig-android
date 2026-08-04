package com.android.feature.extracurricular.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.extracurricular.ui.detail.ExtracurricularDetailScreen
import com.android.feature.extracurricular.ui.list.ExtracurricularListScreen
import com.android.feature.extracurricular.ui.manage.ExtracurricularManageScreen

/** Transitions are inherited from the outer NavHost (see :app NavigationGraph). */
fun NavGraphBuilder.extracurricularNavGraph(navController: NavController) {
    composable(route = ExtracurricularRoutes.LIST) {
        ExtracurricularListScreen(navController = navController)
    }
    composable(
        route = ExtracurricularRoutes.DETAIL,
        arguments = listOf(
            navArgument(ExtracurricularRoutes.ARG_SLUG) { type = NavType.StringType },
            navArgument(ExtracurricularRoutes.ARG_ID) {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            },
        ),
    ) { backStackEntry ->
        val slug = backStackEntry.arguments?.getString(ExtracurricularRoutes.ARG_SLUG).orEmpty()
        val id = backStackEntry.arguments?.getString(ExtracurricularRoutes.ARG_ID)
        ExtracurricularDetailScreen(navController = navController, slug = slug, id = id)
    }
    composable(
        route = ExtracurricularRoutes.MANAGE,
        arguments = listOf(navArgument(ExtracurricularRoutes.ARG_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        val id = backStackEntry.arguments?.getString(ExtracurricularRoutes.ARG_ID).orEmpty()
        ExtracurricularManageScreen(navController = navController, id = id)
    }
}

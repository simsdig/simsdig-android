package com.android.feature.extracurricular.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.extracurricular.ui.detail.ExtracurricularDetailScreen
import com.android.feature.extracurricular.ui.list.ExtracurricularListScreen

/** Transitions are inherited from the outer NavHost (see :app NavigationGraph). */
fun NavGraphBuilder.extracurricularNavGraph(navController: NavController) {
    composable(route = ExtracurricularRoutes.LIST) {
        ExtracurricularListScreen(navController = navController)
    }
    composable(
        route = ExtracurricularRoutes.DETAIL,
        arguments = listOf(navArgument(ExtracurricularRoutes.ARG_SLUG) { type = NavType.StringType }),
    ) { backStackEntry ->
        val slug = backStackEntry.arguments?.getString(ExtracurricularRoutes.ARG_SLUG).orEmpty()
        ExtracurricularDetailScreen(navController = navController, slug = slug)
    }
}

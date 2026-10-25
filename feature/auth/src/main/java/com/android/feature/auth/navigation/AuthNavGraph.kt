package com.android.feature.auth.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.auth.ui.school.SchoolSelectionScreen
import com.android.feature.auth.ui.splash.SplashScreen

fun NavGraphBuilder.authNavGraph(navController: NavController) {
    composable(route = AuthRoutes.SPLASH) {
        SplashScreen(navController = navController)
    }

    composable(
        route = AuthRoutes.SCHOOL_SELECTION + "?message={message}",
        arguments = listOf(
            navArgument("message") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }
        )
    ) { backStackEntry ->
        val message = backStackEntry.arguments?.getString("message")
        SchoolSelectionScreen(navController = navController, message = message)
    }
}

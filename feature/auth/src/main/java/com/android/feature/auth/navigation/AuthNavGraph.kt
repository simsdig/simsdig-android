package com.android.feature.auth.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.auth.ui.login.LoginScreen
import com.android.feature.auth.ui.school.SchoolSelectionScreen
import com.android.feature.auth.ui.splash.SplashScreen

/**
 * Registers the auth entry destinations on :app's OUTER NavHost: [AuthRoutes.SPLASH] (the app's
 * start destination), [AuthRoutes.LOGIN] and [AuthRoutes.SCHOOL_SELECTION] (both accept an
 * optional `?message=` used e.g. by the session-expiry redirect).
 *
 * Transitions are inherited from the outer NavHost (see :app NavigationGraph).
 */
fun NavGraphBuilder.authNavGraph(navController: NavController) {
    composable(route = AuthRoutes.SPLASH) {
        SplashScreen(navController = navController)
    }

    composable(
        route = AuthRoutes.LOGIN + "?message={message}",
        arguments = listOf(
            navArgument("message") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }
        )
    ) { backStackEntry ->
        val message = backStackEntry.arguments?.getString("message")
        LoginScreen(navController = navController, message = message)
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

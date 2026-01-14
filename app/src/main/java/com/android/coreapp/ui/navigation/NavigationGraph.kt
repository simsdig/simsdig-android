package com.android.coreapp.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.android.coreapp.ui.components.BottomBar
import com.android.coreapp.ui.components.BottomBarLayout
import com.android.coreapp.ui.components.clearSessionCookies
import com.android.coreapp.ui.screen.login.LoginScreen
import com.android.coreapp.ui.screen.splash.SplashScreen
import com.android.coreapp.ui.screen.home.HomeScreen
import com.android.coreapp.ui.screen.home.components.TopBarHome
import com.android.coreapp.ui.screen.letter.LetterListScreen
import com.android.coreapp.ui.screen.profile.EditProfileScreen
import com.android.coreapp.ui.screen.profile.ProfileScreen
import com.android.domain.common.Constant


@Composable
fun NavigationGraph(startDestination: String) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = startDestination) {
        authNavigation(navController = navController)
        dashboardNavigation(navController = navController)
        letterNavigation(navController = navController)
        profileNavigation(navController = navController)
    }
}

private fun NavGraphBuilder.authNavigation(navController: NavController){
    composable(
        route = Screen.Splash.route,
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        SplashScreen(navController = navController)
    }

    composable(
        route = Screen.Login.route,
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        LoginScreen(navController = navController)
    }
}

private fun NavGraphBuilder.dashboardNavigation(navController: NavHostController) {
    composable(
        route = "main_screen?tab={tab}",
        arguments = listOf(
            navArgument("tab"){
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }
        ),
        enterTransition = {
            fadeIn(animationSpec = tween(100))
        },
    ) { backStackEntry ->
        val initialTab = backStackEntry.arguments?.getString("tab")
        BottomBarLayout(rootNavController = navController, initialTab = initialTab)
    }
}
private fun NavGraphBuilder.letterNavigation(navController: NavController){
    composable(
        route = Screen.LetterList.route,
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ){
        LetterListScreen(navController = navController)
    }
}

private fun NavGraphBuilder.profileNavigation(navController: NavController){
    composable(
        route = Screen.EditProfile.route,
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        EditProfileScreen(navController = navController)
    }
}


package com.android.coreapp.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.android.coreapp.ui.components.BottomBarLayout
import com.android.coreapp.ui.screen.letter.create.LetterCreateScreen
import com.android.coreapp.ui.screen.letter.detail.LetterDetailScreen
import com.android.coreapp.ui.screen.letter.list.LetterListScreen
import com.android.coreapp.ui.screen.login.LoginScreen
import com.android.coreapp.ui.screen.splash.SplashScreen


import com.android.coreapp.ui.screen.announcement.detail.AnnouncementDetailScreen
import com.android.coreapp.ui.screen.announcement.list.AnnouncementListScreen
import com.android.coreapp.ui.screen.letter.revise.LetterReviseScreen

@Composable
fun NavigationGraph(startDestination: String) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = startDestination) {
        authNavigation(navController = navController)
        dashboardNavigation(navController = navController)
        letterNavigation(navController = navController)
        profileNavigation(navController = navController)
        announcementNavigation(navController = navController)
    }
}

private fun NavGraphBuilder.announcementNavigation(navController: NavController) {
    composable(
        route = Screen.AnnouncementList.route,
        enterTransition = { fadeIn(animationSpec = tween(400)) },
        exitTransition = { fadeOut(animationSpec = tween(300)) }
    ) {
        AnnouncementListScreen(navController = navController)
    }

    composable(
        route = Screen.AnnouncementDetail.route,
        arguments = listOf(
            navArgument("announcementId") { type = NavType.IntType }
        ),
        enterTransition = { fadeIn(animationSpec = tween(400)) },
        exitTransition = { fadeOut(animationSpec = tween(300)) }
    ) { backStackEntry ->
        val id = backStackEntry.arguments?.getInt("announcementId") ?: 0
        AnnouncementDetailScreen(
            navController = navController,
            announcementId = id
        )
    }
}

private fun NavGraphBuilder.authNavigation(navController: NavController) {
    composable(
        route = Screen.Splash.route,
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        SplashScreen(navController = navController)
    }

    composable(
        route = Screen.Login.route + "?message={message}",
        arguments = listOf(
            navArgument("message") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }
        ),
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) { backStackEntry ->
        val message = backStackEntry.arguments?.getString("message")
        LoginScreen(navController = navController, message = message)
    }
}

private fun NavGraphBuilder.dashboardNavigation(navController: NavHostController) {
    composable(
        route = "main_screen?tab={tab}",
        arguments = listOf(
            navArgument("tab") {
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

private fun NavGraphBuilder.letterNavigation(navController: NavController) {
    composable(
        route = Screen.LetterList.route,
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        LetterListScreen(navController = navController)
    }

    composable(
        route = Screen.LetterCreate.route,
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        LetterCreateScreen(
            navController = navController
        )
    }

    composable(
        route = Screen.LetterDetail.route,
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        LetterDetailScreen(
            navController = navController
        )
    }

    composable(
        route = Screen.LetterRevise.route,
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        LetterReviseScreen(
            navController = navController
        )
    }
}

private fun NavGraphBuilder.profileNavigation(navController: NavController) {
    composable(
        route = Screen.EditProfile.route,
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        com.android.coreapp.ui.screen.profile.edit.EditProfileScreen(
            navController = navController
        )
    }
}


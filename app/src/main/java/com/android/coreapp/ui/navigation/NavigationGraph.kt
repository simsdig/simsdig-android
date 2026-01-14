package com.android.coreapp.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.android.coreapp.ui.screen.login.LoginScreen
import com.android.coreapp.ui.screen.splash.SplashScreen
import com.android.coreapp.ui.screen.home.HomeScreen
import com.android.coreapp.ui.screen.letter.LetterListScreen
import com.android.coreapp.ui.screen.profile.EditProfileScreen
import com.android.coreapp.ui.screen.profile.ProfileScreen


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
//    composable(
//        route = Screen.Home.route,
//        enterTransition = {
//            fadeIn(animationSpec = tween(400))
//        },
//        exitTransition = {
//            fadeOut(animationSpec = tween(300))
//        }
//    ) {
//        HomeScreen(navController = navController)
//    }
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
            fadeIn(animationSpec = tween(400))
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

    composable(
        route = Screen.Profile.route,
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        ProfileScreen(navController = navController)
    }
}

// Bottom Bar Navigation
@Composable
fun BottomBarLayout(
    rootNavController: NavHostController,
    initialTab: String? = null
) {
    val navController = rememberNavController()
    val bottomBarScreens = listOf(Screen.Home, Screen.Profile)
    val startDestination = when (initialTab){
        "profile" -> Screen.Profile.route
        "home" -> Screen.Home.route
        else -> Screen.Home.route
    }

    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route

    // Tidak menggunakan Scaffold, langsung Column dengan BottomBar
    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(
                route = Screen.Home.route,
                enterTransition = {
                    when (initialState.destination.route) {
                        Screen.Profile.route -> slideIntoContainer(
                            animationSpec = tween(300),
                            towards = AnimatedContentTransitionScope.SlideDirection.Right
                        )
                        else -> fadeIn(animationSpec = tween(300))
                    }
                },
                exitTransition = {
                    when (targetState.destination.route) {
                        Screen.Profile.route -> slideOutOfContainer(
                            animationSpec = tween(300),
                            towards = AnimatedContentTransitionScope.SlideDirection.Left
                        )
                        else -> fadeOut(animationSpec = tween(300))
                    }
                }
            ) {
                HomeScreen(navController = rootNavController)
            }

            composable(
                route = Screen.Profile.route,
                enterTransition = {
                    when (initialState.destination.route) {
                        Screen.Home.route -> slideIntoContainer(
                            animationSpec = tween(300),
                            towards = AnimatedContentTransitionScope.SlideDirection.Left
                        )
                        else -> fadeIn(animationSpec = tween(300))
                    }
                },
                exitTransition = {
                    when (targetState.destination.route) {
                        Screen.Home.route -> slideOutOfContainer(
                            animationSpec = tween(300),
                            towards = AnimatedContentTransitionScope.SlideDirection.Right
                        )
                        else -> fadeOut(animationSpec = tween(300))
                    }
                }
            ) {
                ProfileScreen(navController = rootNavController)
            }
        }

        // BottomBar di posisi bawah
        if (currentRoute in bottomBarScreens.map { it.route }) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                BottomBar(navController = navController)
            }
        }
    }
}
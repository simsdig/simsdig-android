package com.android.coreapp.ui.components

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.screen.home.HomeScreen
import com.android.coreapp.ui.screen.home.components.TopBarHome
import com.android.coreapp.ui.screen.profile.ProfileScreen
import com.android.coreapp.ui.screen.profile.components.TopBarProfile

@Composable
fun BottomBarLayout(
    rootNavController: NavHostController,
    initialTab: String? = null,
) {
    val navController = rememberNavController()
    val bottomBarScreens = listOf(Screen.Home, Screen.Profile)
    val startDestination = when (initialTab){
        "profile" -> Screen.Profile.route
        "home" -> Screen.Home.route
        else -> Screen.Home.route
    }

    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val shouldShowBottomBar = currentRoute in bottomBarScreens.map { it.route }

    Scaffold(
        topBar = {
            when (currentRoute){
                Screen.Home.route -> {
                    TopBarHome(
                        navController = rootNavController,
                    )
                }
                Screen.Profile.route -> {
                    TopBarProfile()
                }
            }
        },
        bottomBar = {
            if (shouldShowBottomBar) {
                BottomBar(navController = navController)
            }
        },
        containerColor = Color.Transparent,
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(
                route = Screen.Home.route,
                enterTransition = {
                   fadeIn(animationSpec = tween(200))
                },
                exitTransition = {
                     fadeOut(animationSpec = tween(200))
                }
            ) {
                HomeScreen(navController = rootNavController)
            }

            composable(
                route = Screen.Profile.route,
                enterTransition = {
                    fadeIn(animationSpec = tween(200))
                },
                exitTransition = {
                    fadeOut(animationSpec = tween(200))
                }
            ) {
                ProfileScreen(navController = rootNavController)
            }
        }
    }
}
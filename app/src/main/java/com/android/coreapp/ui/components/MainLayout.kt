package com.android.coreapp.ui.components

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.android.coreapp.ui.navigation.Screen
import com.android.feature.announcement.navigation.AnnouncementListTabRoute
import com.android.coreapp.ui.screen.home.HomeScreen
import com.android.feature.lms.navigation.LmsKelasTabRoute
import com.android.feature.profile.navigation.ProfileTabRoute

@Composable
fun BottomBarLayout(
    rootNavController: NavHostController,
    initialTab: String? = null,
) {
    val navController = rememberNavController()
    val bottomBarScreens = listOf(Screen.Home, Screen.Kelas, Screen.AnnouncementList, Screen.Profile)
    val startDestination = when (initialTab){
        "profile" -> Screen.Profile.route
        "announcement" -> Screen.AnnouncementList.route
        "kelas" -> Screen.Kelas.route
        "home" -> Screen.Home.route
        else -> Screen.Home.route
    }

    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val shouldShowBottomBar = currentRoute in bottomBarScreens.map { it.route }

    Scaffold(
        bottomBar = {
            if (shouldShowBottomBar) {
                BottomBar(
                    navController = navController,
                    // The scanner is a full-screen destination outside the tab host, so it goes
                    // on the root controller — the tab bar stays behind it, not under it.
                    onScanClick = { rootNavController.navigate(Screen.QrScan.route) }
                )
            }
        },
        containerColor = Color.Transparent,
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            // Bottom-bar tabs are siblings, not a stack: they carry no direction, so
            // switching is instant. Any animation here only delays the tap.
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            composable(route = Screen.Home.route) {
                HomeScreen(
                    navController = rootNavController,
                    tabNavController = navController
                )
            }

            composable(route = Screen.Kelas.route) {
                LmsKelasTabRoute(navController = rootNavController)
            }

            composable(route = Screen.AnnouncementList.route) {
                AnnouncementListTabRoute(navController = rootNavController)
            }

            composable(route = Screen.Profile.route) {
                ProfileTabRoute(navController = rootNavController)
            }
        }
    }
}
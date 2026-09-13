package com.android.coreapp.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.android.coreapp.ui.components.BottomBarLayout
import com.android.coreapp.ui.screen.notification.NotificationScreen
import com.android.core.common.SessionExpiredEvent
import com.android.core.notification.push.PushNavigationEvent
import com.android.feature.achievement.navigation.achievementNavGraph
import com.android.feature.announcement.navigation.announcementNavGraph
import com.android.feature.attendance.navigation.attendanceNavGraph
import com.android.feature.auth.navigation.authNavGraph
import com.android.feature.calendar.navigation.calendarNavGraph
import com.android.feature.cbt.navigation.cbtNavGraph
import com.android.feature.classroster.navigation.classRosterNavGraph
import com.android.feature.directory.navigation.directoryNavGraph
import com.android.feature.extracurricular.navigation.extracurricularNavGraph
import com.android.feature.jadwal.navigation.jadwalNavGraph
import com.android.feature.letter.navigation.letterNavGraph
import com.android.feature.lms.navigation.lmsNavGraph
import com.android.feature.lms.navigation.teacherLmsNavGraph
import com.android.feature.profile.navigation.profileNavGraph
import com.android.feature.qrscan.navigation.qrScanNavGraph
import com.android.feature.roombooking.navigation.roomBookingNavGraph
import com.android.feature.studentcard.navigation.studentCardNavGraph
import kotlinx.coroutines.flow.first
import org.koin.compose.koinInject

/** Duration of the push/pop slide. Kept short so navigation feels immediate. */
private const val NavTransitionMillis = 280

/**
 * The entry flow. A notification tap waits until the app is off all three of these before it
 * navigates — anywhere else means the user is signed in, including a screen they drilled into.
 */
private val AuthRoutes = setOf(
    Screen.Splash.route,
    Screen.SchoolSelection.route,
)

@Composable
fun NavigationGraph(startDestination: String) {
    val navController = rememberNavController()
    val pushRouteResolver: PushRouteResolver = koinInject()

    LaunchedEffect(Unit) {
        PushNavigationEvent.taps.collect { message ->
            // A cold-start tap arrives while splash is still deciding where to go, and a tap by a
            // signed-out user must not drop them into a gated screen. The message sits in the
            // channel until the app is past auth — which, on a warm app, is already true, because
            // a listener added to a NavController is called back with its current destination.
            navController.currentBackStackEntryFlow.first { entry ->
                val route = entry.destination.route?.substringBefore('?')
                route != null && route !in AuthRoutes
            }
            val route = pushRouteResolver.resolve(message)
            if (route == null) {
                // Nothing to open — the app is already in the foreground, which is the whole of
                // what a tap on an unrecognised type can promise.
                return@collect
            }
            navController.navigate(route)
        }
    }

    LaunchedEffect(Unit) {
        SessionExpiredEvent.sessionExpired.collect {
            // Nothing to clear before navigating since SG-4: the tokens are dropped by whoever
            // raised this, and there is no WebView cookie jar left to empty.
            // Both flavors go back to the picker (AND-130). A development build used to skip it and
            // re-seed the staging host from BuildConfig instead, which is the one thing an expired
            // session must not do: the server the next sign-in talks to is the user's to choose.
            navController.navigate(Screen.SchoolSelection.route + "?message=Sesi telah berakhir, silakan login kembali") {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        // Stack motion for the whole app: a push slides the new screen in from the
        // right, a pop reverses it. Set once here so every destination inherits it —
        // individual `composable(...)` calls should not re-declare transitions.
        enterTransition = { slideIntoContainer(SlideDirection.Left, tween(NavTransitionMillis)) },
        exitTransition = { slideOutOfContainer(SlideDirection.Left, tween(NavTransitionMillis)) },
        popEnterTransition = { slideIntoContainer(SlideDirection.Right, tween(NavTransitionMillis)) },
        popExitTransition = { slideOutOfContainer(SlideDirection.Right, tween(NavTransitionMillis)) },
    ) {
        authNavGraph(navController = navController)
        dashboardNavigation(navController = navController)
        notificationNavigation(navController = navController)
        letterNavGraph(navController = navController)
        attendanceNavGraph(navController = navController)
        achievementNavGraph(navController = navController)
        extracurricularNavGraph(navController = navController)
        calendarNavGraph(navController = navController)
        roomBookingNavGraph(navController = navController)
        jadwalNavGraph(navController = navController)
        profileNavGraph(navController = navController)
        announcementNavGraph(navController = navController)
        lmsNavGraph(navController = navController)
        teacherLmsNavGraph(navController = navController)
        cbtNavGraph(navController = navController)
        classRosterNavGraph(navController = navController)
        directoryNavGraph(navController = navController)
        qrScanNavGraph(navController = navController)
        studentCardNavGraph(navController = navController)
    }
}

/**
 * The notification inbox. It sits on the **root** host next to [dashboardNavigation] rather than
 * inside the bottom-bar host, so it covers the tab bar instead of being framed by it — the bell is
 * a place the user goes to and comes back from, not a fifth tab — and it inherits the app-wide
 * slide transitions declared once on the NavHost above.
 */
private fun NavGraphBuilder.notificationNavigation(navController: NavHostController) {
    composable(route = Screen.NotificationList.route) {
        NotificationScreen(navController = navController)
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
    ) { backStackEntry ->
        val initialTab = backStackEntry.arguments?.getString("tab")
        BottomBarLayout(rootNavController = navController, initialTab = initialTab)
    }
}


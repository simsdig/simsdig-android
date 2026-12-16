package com.android.coreapp.ui.navigation

import android.util.Log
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
import com.android.core.common.assessment.AssessmentSession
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
import com.android.feature.violation.navigation.violationNavGraph
import kotlinx.coroutines.flow.first
import org.koin.compose.koinInject

private const val NavTransitionMillis = 280
private const val PushTapTag = "PushTap"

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
            // A cold-start tap arrives while splash is deciding, and a signed-out tap must not reach a gated screen: the message waits in the channel until past auth.
            navController.currentBackStackEntryFlow.first { entry ->
                val route = entry.destination.route?.substringBefore('?')
                route != null && route !in AuthRoutes
            }
            // Navigating over an exam or quiz takes the runner out of composition and lifts its lockdown,
            // so the tap waits for the attempt to end (SG-479).
            AssessmentSession.active.first { !it }
            val route = pushRouteResolver.resolve(message)
            if (route == null) {
                return@collect
            }
            // The route is built from server data. One that matches no destination makes navigate throw, and a throw here closes the app (SG-333).
            try {
                navController.navigate(route)
            } catch (e: IllegalArgumentException) {
                Log.w(PushTapTag, "No destination for a notification tap: $route", e)
            }
        }
    }

    LaunchedEffect(Unit) {
        SessionExpiredEvent.sessionExpired.collect {
            // Both flavors go back to the picker; a development build must not re-seed the staging host on an expired session (AND-130).
            navController.navigate(Screen.SchoolSelection.route + "?message=Sesi telah berakhir, silakan login kembali") {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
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
        violationNavGraph(navController = navController)
    }
}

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


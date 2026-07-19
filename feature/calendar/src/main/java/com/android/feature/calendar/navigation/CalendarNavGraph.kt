package com.android.feature.calendar.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.android.feature.calendar.ui.calendar.CalendarScreen

/** Transitions are inherited from the outer NavHost (see :app NavigationGraph). */
fun NavGraphBuilder.calendarNavGraph(navController: NavController) {
    composable(route = CalendarRoutes.CALENDAR) {
        CalendarScreen(navController = navController)
    }
}

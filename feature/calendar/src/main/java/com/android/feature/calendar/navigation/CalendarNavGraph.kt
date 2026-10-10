package com.android.feature.calendar.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.calendar.ui.calendar.CalendarScreen
import com.android.feature.calendar.ui.form.EntryFormScreen

/** Transitions are inherited from the outer NavHost (see :app NavigationGraph). */
fun NavGraphBuilder.calendarNavGraph(navController: NavController) {
    composable(
        route = CalendarRoutes.CALENDAR,
        arguments = listOf(optionalString(CalendarRoutes.DATE_ARG)),
    ) {
        CalendarScreen(navController = navController)
    }

    composable(
        route = CalendarRoutes.ENTRY_FORM,
        arguments = listOf(optionalString(CalendarRoutes.ENTRY_ID_ARG), optionalString(CalendarRoutes.DATE_ARG)),
    ) {
        EntryFormScreen(navController = navController)
    }
}

private fun optionalString(name: String) = navArgument(name) {
    type = NavType.StringType
    nullable = true
    defaultValue = null
}

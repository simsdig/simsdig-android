package com.android.feature.classroster.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.classroster.ui.detail.ClassRosterDetailScreen
import com.android.feature.classroster.ui.list.ClassRosterListScreen

fun NavGraphBuilder.classRosterNavGraph(navController: NavController) {
    composable(route = ClassRosterRoutes.LIST) {
        ClassRosterListScreen(navController = navController)
    }
    composable(
        route = ClassRosterRoutes.DETAIL,
        arguments = listOf(navArgument(ClassRosterRoutes.ARG_CLASS_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        val classId = backStackEntry.arguments?.getString(ClassRosterRoutes.ARG_CLASS_ID).orEmpty()
        ClassRosterDetailScreen(navController = navController, classId = classId)
    }
}

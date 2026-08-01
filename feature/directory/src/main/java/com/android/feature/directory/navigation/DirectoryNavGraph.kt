package com.android.feature.directory.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.ui.list.DirectoryListScreen

/** Transitions are inherited from the outer NavHost (see :app NavigationGraph). */
fun NavGraphBuilder.directoryNavGraph(navController: NavController) {
    composable(
        route = DirectoryRoutes.LIST,
        arguments = listOf(navArgument(DirectoryRoutes.ARG_KIND) { type = NavType.StringType }),
    ) { backStackEntry ->
        val kind = DirectoryKind.fromRoute(backStackEntry.arguments?.getString(DirectoryRoutes.ARG_KIND))
        DirectoryListScreen(navController = navController, kind = kind)
    }
}

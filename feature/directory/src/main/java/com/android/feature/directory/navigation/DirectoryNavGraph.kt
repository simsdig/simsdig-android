package com.android.feature.directory.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.ui.detail.DirectoryDetailScreen
import com.android.feature.directory.ui.edit.DirectoryEditScreen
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
    composable(
        route = DirectoryRoutes.DETAIL,
        arguments = listOf(
            navArgument(DirectoryRoutes.ARG_KIND) { type = NavType.StringType },
            navArgument(DirectoryRoutes.ARG_PROFILE_ID) { type = NavType.StringType },
            navArgument(DirectoryRoutes.ARG_USER_ID) { type = NavType.StringType },
        ),
    ) { backStackEntry ->
        val args = backStackEntry.arguments
        DirectoryDetailScreen(
            navController = navController,
            kind = DirectoryKind.fromRoute(args?.getString(DirectoryRoutes.ARG_KIND)),
            profileId = args?.getString(DirectoryRoutes.ARG_PROFILE_ID).orEmpty(),
            userId = args?.getString(DirectoryRoutes.ARG_USER_ID).orEmpty(),
        )
    }
    composable(
        route = DirectoryRoutes.EDIT,
        arguments = listOf(
            navArgument(DirectoryRoutes.ARG_KIND) { type = NavType.StringType },
            navArgument(DirectoryRoutes.ARG_PROFILE_ID) { type = NavType.StringType },
            navArgument(DirectoryRoutes.ARG_USER_ID) { type = NavType.StringType },
        ),
    ) { backStackEntry ->
        val args = backStackEntry.arguments
        DirectoryEditScreen(
            navController = navController,
            kind = DirectoryKind.fromRoute(args?.getString(DirectoryRoutes.ARG_KIND)),
            profileId = args?.getString(DirectoryRoutes.ARG_PROFILE_ID).orEmpty(),
            userId = args?.getString(DirectoryRoutes.ARG_USER_ID).orEmpty(),
        )
    }
}

package com.android.feature.achievement.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.android.feature.achievement.ui.create.AchievementCreateScreen
import com.android.feature.achievement.ui.detail.AchievementDetailScreen
import com.android.feature.achievement.ui.list.AchievementListScreen

fun NavGraphBuilder.achievementNavGraph(navController: NavController) {
    composable(route = AchievementRoutes.LIST) {
        AchievementListScreen(navController = navController)
    }

    composable(route = AchievementRoutes.CREATE) {
        AchievementCreateScreen(navController = navController)
    }

    composable(route = AchievementRoutes.DETAIL) {
        AchievementDetailScreen(navController = navController)
    }

    composable(route = AchievementRoutes.EDIT) { entry ->
        AchievementCreateScreen(
            navController = navController,
            achievementId = entry.arguments?.getString(AchievementRoutes.ARG_ACHIEVEMENT_ID)
        )
    }
}

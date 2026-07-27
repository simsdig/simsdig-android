package com.android.feature.cbt.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.cbt.ui.examlist.ExamListScreen
import com.android.feature.cbt.ui.placeholder.ExamPlaceholderScreen

/** Transitions are inherited from the outer NavHost (see :app NavigationGraph). */
fun NavGraphBuilder.cbtNavGraph(navController: NavController) {
    composable(route = CbtRoutes.EXAM_LIST) {
        ExamListScreen(navController = navController)
    }

    // Placeholder until AND-48 (Start Exam Attempt flow) lands.
    composable(
        route = CbtRoutes.EXAM_START,
        arguments = listOf(navArgument("examId") { type = NavType.StringType }),
    ) {
        ExamPlaceholderScreen(
            title = "Mulai Ujian",
            message = "Fitur mengerjakan ujian akan segera hadir.",
            navController = navController,
        )
    }

    // Placeholder until AND-54 (post-submit result screen) lands.
    composable(
        route = CbtRoutes.EXAM_RESULT,
        arguments = listOf(navArgument("examId") { type = NavType.StringType }),
    ) {
        ExamPlaceholderScreen(
            title = "Hasil Ujian",
            message = "Halaman hasil ujian akan segera hadir.",
            navController = navController,
        )
    }
}

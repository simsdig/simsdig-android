package com.android.feature.cbt.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.ui.examdetail.ExamDetailScreen
import com.android.feature.cbt.ui.examlist.ExamListScreen
import com.android.feature.cbt.ui.examrunner.ExamRunnerScreen
import com.android.feature.cbt.ui.examstart.ExamStartScreen
import com.android.feature.cbt.ui.placeholder.ExamPlaceholderScreen

/** Transitions are inherited from the outer NavHost (see :app NavigationGraph). */
fun NavGraphBuilder.cbtNavGraph(navController: NavController) {
    composable(route = CbtRoutes.EXAM_LIST) {
        ExamListScreen(navController = navController)
    }

    composable(
        route = CbtRoutes.EXAM_DETAIL,
        arguments = listOf(
            navArgument("examId") { type = NavType.StringType },
            navArgument("displayStatus") { type = NavType.StringType },
            navArgument("attemptStatus") { type = NavType.StringType },
        ),
    ) { backStackEntry ->
        val attemptStatusArg = backStackEntry.arguments?.getString("attemptStatus")
        ExamDetailScreen(
            navController = navController,
            examId = backStackEntry.arguments?.getString("examId").orEmpty(),
            displayStatus = ExamDisplayStatus.entries.find {
                it.name == backStackEntry.arguments?.getString("displayStatus")
            } ?: ExamDisplayStatus.NOT_STARTED,
            attemptStatus = ExamAttemptStatus.entries.find { it.name == attemptStatusArg },
        )
    }

    composable(
        route = CbtRoutes.EXAM_START,
        arguments = listOf(
            navArgument("examId") { type = NavType.StringType },
            navArgument("requireLocation") { type = NavType.BoolType; defaultValue = false },
        ),
    ) { backStackEntry ->
        ExamStartScreen(
            navController = navController,
            examId = backStackEntry.arguments?.getString("examId").orEmpty(),
            requireLocation = backStackEntry.arguments?.getBoolean("requireLocation") ?: false,
        )
    }

    composable(
        route = CbtRoutes.EXAM_RUNNER,
        arguments = listOf(
            navArgument("examId") { type = NavType.StringType },
            navArgument("attemptId") { type = NavType.StringType },
        ),
    ) { backStackEntry ->
        ExamRunnerScreen(
            navController = navController,
            examId = backStackEntry.arguments?.getString("examId").orEmpty(),
            attemptId = backStackEntry.arguments?.getString("attemptId").orEmpty(),
        )
    }

    // Placeholder until AND-54 (post-submit result screen) lands.
    composable(
        route = CbtRoutes.EXAM_RESULT,
        arguments = listOf(
            navArgument("examId") { type = NavType.StringType },
            navArgument("locked") { type = NavType.BoolType; defaultValue = false },
        ),
    ) { backStackEntry ->
        val locked = backStackEntry.arguments?.getBoolean("locked") ?: false
        ExamPlaceholderScreen(
            title = if (locked) "Ujian Terkunci" else "Hasil Ujian",
            message = if (locked) {
                "Ujian ini dikunci karena kamu melebihi batas keluar dari aplikasi selama ujian. " +
                    "Jawabanmu tetap tersimpan dan sudah dinilai; hubungi pengawas ujian untuk membuka kembali."
            } else {
                "Halaman hasil ujian akan segera hadir."
            },
            navController = navController,
        )
    }
}

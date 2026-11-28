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
import com.android.feature.cbt.ui.examproof.ExamProofScreen
import com.android.feature.cbt.ui.examresult.ExamResultScreen
import com.android.feature.cbt.ui.examrunner.ExamRunnerScreen
import com.android.feature.cbt.ui.examstart.ExamStartScreen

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
            navArgument("attemptId") { type = NavType.StringType; defaultValue = "" },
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
            attemptId = backStackEntry.arguments?.getString("attemptId")?.takeIf { it.isNotBlank() },
        )
    }

    composable(
        route = CbtRoutes.EXAM_START,
        arguments = listOf(
            navArgument("examId") { type = NavType.StringType },
            navArgument("requireLocation") { type = NavType.BoolType; defaultValue = false },
            navArgument("enforceIntegrity") { type = NavType.BoolType; defaultValue = false },
            navArgument("resume") { type = NavType.BoolType; defaultValue = false },
        ),
    ) { backStackEntry ->
        ExamStartScreen(
            navController = navController,
            examId = backStackEntry.arguments?.getString("examId").orEmpty(),
            requireLocation = backStackEntry.arguments?.getBoolean("requireLocation") ?: false,
            enforceIntegrity = backStackEntry.arguments?.getBoolean("enforceIntegrity") ?: false,
            resume = backStackEntry.arguments?.getBoolean("resume") ?: false,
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

    composable(
        route = CbtRoutes.EXAM_PROOF,
        arguments = listOf(
            navArgument("examId") { type = NavType.StringType },
            navArgument("attemptId") { type = NavType.StringType },
            navArgument("fromDetail") { type = NavType.BoolType; defaultValue = false },
        ),
    ) { backStackEntry ->
        ExamProofScreen(
            navController = navController,
            examId = backStackEntry.arguments?.getString("examId").orEmpty(),
            attemptId = backStackEntry.arguments?.getString("attemptId").orEmpty(),
            fromDetail = backStackEntry.arguments?.getBoolean("fromDetail") ?: false,
        )
    }

    composable(
        route = CbtRoutes.EXAM_RESULT,
        arguments = listOf(
            navArgument("examId") { type = NavType.StringType },
            navArgument("attemptId") { type = NavType.StringType },
            navArgument("locked") { type = NavType.BoolType; defaultValue = false },
        ),
    ) { backStackEntry ->
        ExamResultScreen(
            navController = navController,
            examId = backStackEntry.arguments?.getString("examId").orEmpty(),
            attemptId = backStackEntry.arguments?.getString("attemptId").orEmpty(),
            locked = backStackEntry.arguments?.getBoolean("locked") ?: false,
        )
    }
}

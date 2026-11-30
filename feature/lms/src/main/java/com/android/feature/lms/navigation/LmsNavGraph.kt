package com.android.feature.lms.navigation

import com.android.core.designsystem.components.toast.ToastManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.lms.ui.assignmentdetail.AssignmentDetailScreen
import com.android.feature.lms.ui.coursedetail.CourseDetailScreen
import com.android.feature.lms.ui.courses.CoursesContent
import com.android.feature.lms.ui.courses.CoursesEffect
import com.android.feature.lms.ui.courses.CoursesViewModel
import com.android.feature.lms.ui.materialdetail.MaterialDetailScreen
import com.android.feature.lms.ui.quizattempt.QuizAttemptScreen
import com.android.feature.lms.ui.quizdetail.QuizDetailScreen
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun LmsCoursesTabRoute(
    navController: NavController,
    modifier: Modifier = Modifier,
) {
    val viewModel: CoursesViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is CoursesEffect.NavigateToCourse ->
                    navController.navigate(LmsRoutes.courseDetail(effect.courseId))

                is CoursesEffect.ShowToast ->
                    ToastManager.showToast(effect.message)
            }
        }
    }

    CoursesContent(
        uiState = uiState,
        onOpenCourse = viewModel::openCourse,
        onQueryChange = viewModel::onQueryChange,
        onSortChange = viewModel::onSortChange,
        onRefresh = viewModel::refresh,
        modifier = modifier,
    )
}

fun NavGraphBuilder.lmsNavGraph(navController: NavController) {
    composable(
        route = LmsRoutes.COURSE_DETAIL,
        arguments = listOf(navArgument(LmsRoutes.ARG_COURSE_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        val courseId = backStackEntry.arguments?.getString(LmsRoutes.ARG_COURSE_ID).orEmpty()
        CourseDetailScreen(
            navController = navController,
            courseId = courseId,
            resultHandle = backStackEntry.savedStateHandle,
        )
    }

    composable(
        route = LmsRoutes.MATERIAL_DETAIL,
        arguments = listOf(
            navArgument(LmsRoutes.ARG_COURSE_ID) { type = NavType.StringType },
            navArgument(LmsRoutes.ARG_MATERIAL_ID) { type = NavType.StringType },
        ),
    ) { backStackEntry ->
        val courseId = backStackEntry.arguments?.getString(LmsRoutes.ARG_COURSE_ID).orEmpty()
        val materialId = backStackEntry.arguments?.getString(LmsRoutes.ARG_MATERIAL_ID).orEmpty()
        MaterialDetailScreen(navController = navController, courseId = courseId, materialId = materialId)
    }

    composable(
        route = LmsRoutes.ASSIGNMENT_DETAIL,
        arguments = listOf(navArgument(LmsRoutes.ARG_ASSIGNMENT_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        val assignmentId = backStackEntry.arguments?.getString(LmsRoutes.ARG_ASSIGNMENT_ID).orEmpty()
        AssignmentDetailScreen(navController = navController, assignmentId = assignmentId)
    }

    composable(
        route = LmsRoutes.QUIZ_DETAIL,
        arguments = listOf(navArgument(LmsRoutes.ARG_QUIZ_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        val quizId = backStackEntry.arguments?.getString(LmsRoutes.ARG_QUIZ_ID).orEmpty()
        QuizDetailScreen(
            navController = navController,
            quizId = quizId,
            resultHandle = backStackEntry.savedStateHandle,
        )
    }

    composable(
        route = LmsRoutes.QUIZ_ATTEMPT,
        arguments = listOf(navArgument(LmsRoutes.ARG_QUIZ_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        val quizId = backStackEntry.arguments?.getString(LmsRoutes.ARG_QUIZ_ID).orEmpty()
        QuizAttemptScreen(navController = navController, quizId = quizId)
    }

    composable(
        route = LmsRoutes.QUIZ_ATTEMPT_RESULT,
        arguments = listOf(navArgument(LmsRoutes.ARG_ATTEMPT_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        val attemptId = backStackEntry.arguments?.getString(LmsRoutes.ARG_ATTEMPT_ID).orEmpty()
        QuizAttemptScreen(navController = navController, attemptId = attemptId)
    }
}

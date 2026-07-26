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
import com.android.core.common.session.SessionRepository
import com.android.core.common.user.model.UserType
import com.android.feature.lms.ui.teacher.coursedetail.TeacherCourseDetailScreen
import com.android.feature.lms.ui.teacher.coursesettings.TeacherCourseSettingsScreen
import com.android.feature.lms.ui.teacher.courses.TeacherCoursesContent
import com.android.feature.lms.ui.teacher.courses.TeacherCoursesEffect
import com.android.feature.lms.ui.teacher.courses.TeacherCoursesViewModel
import com.android.feature.lms.ui.teacher.dashboard.TeacherDashboardScreen
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/**
 * Bottom-tab root for the "Kelas" tab, branched by role: teacher gets the monitoring UI, everyone
 * else (student today) keeps the existing [LmsCoursesTabRoute]. Hosted by :app inside the nested tab
 * NavHost and handed the OUTER rootNavController so taps push full-screen routes on the outer graph.
 */
@Composable
fun LmsKelasTabRoute(
    navController: NavController,
    modifier: Modifier = Modifier,
    sessionRepository: SessionRepository = koinInject(),
) {
    val userType by sessionRepository.getUserTypeFlow().collectAsStateWithLifecycle(initialValue = null)
    val isTeacher = UserType.fromString(userType) == UserType.TEACHER

    if (isTeacher) {
        TeacherCoursesTabRoute(navController = navController, modifier = modifier)
    } else {
        LmsCoursesTabRoute(navController = navController, modifier = modifier)
    }
}

@Composable
fun TeacherCoursesTabRoute(
    navController: NavController,
    modifier: Modifier = Modifier,
) {
    val viewModel: TeacherCoursesViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is TeacherCoursesEffect.NavigateToCourse ->
                    navController.navigate(TeacherLmsRoutes.teacherCourseDetail(effect.courseId))

                TeacherCoursesEffect.NavigateToDashboard ->
                    navController.navigate(TeacherLmsRoutes.TEACHER_DASHBOARD)

                is TeacherCoursesEffect.ShowToast ->
                    ToastManager.showToast(effect.message)
            }
        }
    }

    TeacherCoursesContent(
        uiState = uiState,
        onOpenCourse = viewModel::openCourse,
        onOpenDashboard = viewModel::openDashboard,
        onQueryChange = viewModel::onQueryChange,
        onRefresh = viewModel::refresh,
        modifier = modifier,
    )
}

/** Registers the teacher LMS full-screen destinations: dashboard + course-detail hub. */
fun NavGraphBuilder.teacherLmsNavGraph(navController: NavController) {
    composable(route = TeacherLmsRoutes.TEACHER_DASHBOARD) {
        TeacherDashboardScreen(navController = navController)
    }

    composable(
        route = TeacherLmsRoutes.TEACHER_COURSE_DETAIL,
        arguments = listOf(navArgument(TeacherLmsRoutes.ARG_COURSE_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        val courseId = backStackEntry.arguments?.getString(TeacherLmsRoutes.ARG_COURSE_ID).orEmpty()
        TeacherCourseDetailScreen(navController = navController, courseId = courseId)
    }

    composable(
        route = TeacherLmsRoutes.TEACHER_COURSE_SETTINGS,
        arguments = listOf(navArgument(TeacherLmsRoutes.ARG_COURSE_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        val courseId = backStackEntry.arguments?.getString(TeacherLmsRoutes.ARG_COURSE_ID).orEmpty()
        TeacherCourseSettingsScreen(navController = navController, courseId = courseId)
    }
}

package com.android.feature.lms.ui.teacher.dashboard

import com.android.core.designsystem.components.toast.ToastManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.lms.navigation.TeacherLmsRoutes
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun TeacherDashboardScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: TeacherDashboardViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is TeacherDashboardEffect.NavigateToCourse ->
                    navController.navigate(TeacherLmsRoutes.teacherCourseDetail(effect.courseId))

                is TeacherDashboardEffect.ShowToast ->
                    ToastManager.showToast(effect.message)
            }
        }
    }

    TeacherDashboardContent(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onOpenCourse = viewModel::openCourse,
        onRefresh = viewModel::refresh,
        modifier = modifier,
    )
}

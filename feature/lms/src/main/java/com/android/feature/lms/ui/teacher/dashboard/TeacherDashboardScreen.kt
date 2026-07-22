package com.android.feature.lms.ui.teacher.dashboard

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is TeacherDashboardEffect.NavigateToCourse ->
                    navController.navigate(TeacherLmsRoutes.teacherCourseDetail(effect.courseId))

                is TeacherDashboardEffect.ShowToast ->
                    Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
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

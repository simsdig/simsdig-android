package com.android.feature.lms.ui.coursedetail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.lms.navigation.LmsRoutes
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun CourseDetailScreen(
    navController: NavController,
    courseId: String,
    modifier: Modifier = Modifier,
    viewModel: CourseDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(courseId) {
        viewModel.load(courseId)
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is CourseDetailEffect.NavigateToMaterial ->
                    navController.navigate(LmsRoutes.materialDetail(courseId, effect.materialId))

                is CourseDetailEffect.NavigateToAssignment ->
                    navController.navigate(LmsRoutes.assignmentDetail(effect.assignmentId))

                is CourseDetailEffect.NavigateToQuiz ->
                    navController.navigate(LmsRoutes.quizDetail(effect.quizId))

                CourseDetailEffect.NavigateBack -> navController.popBackStack()
            }
        }
    }

    CourseDetailContent(
        uiState = uiState,
        onBack = viewModel::back,
        onSelectTab = viewModel::selectTab,
        onOpenMaterial = viewModel::openMaterial,
        onOpenAssignment = viewModel::openAssignment,
        onOpenQuiz = viewModel::openQuiz,
        onRefresh = viewModel::refresh,
        modifier = modifier,
    )
}

package com.android.feature.lms.ui.coursedetail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.feature.lms.navigation.LmsRoutes
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun CourseDetailScreen(
    navController: NavController,
    courseId: String,
    // This destination's own handle: during a predictive back gesture `currentBackStackEntry` is still the
    // screen being left, so reading through the controller would miss the flag.
    resultHandle: SavedStateHandle,
    modifier: Modifier = Modifier,
    viewModel: CourseDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(courseId) {
        viewModel.load(courseId)
    }

    // Set by a detail screen that met a 404, so a scheduled item leaves the list the student opened it from.
    val classworkChanged by resultHandle.getStateFlow(LmsRoutes.RESULT_CLASSWORK_CHANGED, false)
        .collectAsStateWithLifecycle()

    LaunchedEffect(classworkChanged) {
        if (classworkChanged) {
            resultHandle[LmsRoutes.RESULT_CLASSWORK_CHANGED] = false
            viewModel.refreshClasswork()
        }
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
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

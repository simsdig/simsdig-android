package com.android.feature.lms.ui.teacher.coursesettings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.common.files.readPickedFile
import com.android.core.designsystem.components.toast.ToastManager
import com.android.feature.lms.navigation.TeacherLmsRoutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun TeacherCourseSettingsScreen(
    navController: NavController,
    courseId: String,
    modifier: Modifier = Modifier,
    viewModel: TeacherCourseSettingsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(courseId) {
        viewModel.load(courseId)
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                TeacherCourseSettingsEffect.NavigateBack -> navController.popBackStack()

                is TeacherCourseSettingsEffect.ShowToast ->
                    ToastManager.showToast(effect.message)

                TeacherCourseSettingsEffect.CourseChanged ->
                    navController.previousBackStackEntry?.savedStateHandle
                        ?.set(TeacherLmsRoutes.RESULT_COURSE_CHANGED, true)
            }
        }
    }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        uri?.let {
            scope.launch(Dispatchers.IO) {
                viewModel.pickCover(context.contentResolver.readPickedFile(it, MAX_COVER_BYTES), it)
            }
        }
    }

    TeacherCourseSettingsContent(
        uiState = uiState,
        onBack = viewModel::back,
        onRetry = viewModel::retry,
        onPickCover = {
            coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onDescriptionChange = viewModel::updateDescription,
        onSave = viewModel::save,
        onRequestArchiveConfirm = viewModel::requestArchiveConfirm,
        onDismissArchiveConfirm = viewModel::dismissArchiveConfirm,
        onConfirmArchiveToggle = viewModel::confirmArchiveToggle,
        modifier = modifier,
    )
}

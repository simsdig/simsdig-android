package com.android.feature.lms.ui.teacher.coursedetail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ToastManager
import com.android.feature.lms.navigation.TeacherLmsRoutes
import com.android.feature.lms.util.ReportExporter
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun TeacherCourseDetailScreen(
    navController: NavController,
    courseId: String,
    modifier: Modifier = Modifier,
    viewModel: TeacherCourseDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(courseId) {
        viewModel.load(courseId)
    }

    // Set by the settings screen (via its previousBackStackEntry) right before popping back after a
    // description/cover save or archive/restore toggle — the header snapshot already in memory is stale.
    LaunchedEffect(Unit) {
        val changed = navController.currentBackStackEntry?.savedStateHandle
            ?.remove<Boolean>(TeacherLmsRoutes.RESULT_COURSE_CHANGED)
        if (changed == true) viewModel.reloadHeader()
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                TeacherCourseDetailEffect.NavigateBack -> navController.popBackStack()

                is TeacherCourseDetailEffect.ShowToast ->
                    ToastManager.showToast(effect.message)

                is TeacherCourseDetailEffect.SaveReport -> scope.launch {
                    runCatching {
                        val uri = ReportExporter.saveToDownloads(context, effect.report)
                        ToastManager.showToast("Tersimpan: ${effect.report.fileName}")
                        ReportExporter.share(context, uri, effect.report.mimeType)
                    }.onFailure {
                        ToastManager.showToast("Gagal menyimpan laporan")
                    }
                }
            }
        }
    }

    TeacherCourseDetailContent(
        uiState = uiState,
        onBack = viewModel::back,
        onOpenSettings = { navController.navigate(TeacherLmsRoutes.teacherCourseSettings(courseId)) },
        onSelectTab = viewModel::selectTab,
        onRefresh = viewModel::refresh,
        onRequestExport = viewModel::requestExport,
        onDismissExportSheet = viewModel::dismissExportSheet,
        onExportAs = viewModel::exportAs,
        onReorderSection = viewModel::reorderSection,
        onReorderSections = viewModel::reorderSections,
        onMoveClasswork = viewModel::moveClasswork,
        onRequestMoveToTopic = viewModel::requestMoveToTopic,
        onConfirmMoveToTopic = viewModel::confirmMoveToTopic,
        onDismissMoveSheet = viewModel::dismissMoveSheet,
        modifier = modifier,
    )
}

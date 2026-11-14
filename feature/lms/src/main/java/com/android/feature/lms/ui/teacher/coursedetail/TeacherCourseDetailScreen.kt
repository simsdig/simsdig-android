package com.android.feature.lms.ui.teacher.coursedetail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.android.core.designsystem.components.files.rememberSaveLocationPicker
import com.android.core.designsystem.components.files.savesToPublicDownloads
import com.android.core.designsystem.components.files.writeToDocument
import com.android.core.designsystem.components.toast.ToastManager
import com.android.feature.lms.navigation.TeacherLmsRoutes
import com.android.feature.lms.util.ReportExporter
import kotlinx.coroutines.CancellationException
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
    val savePicker = rememberSaveLocationPicker()

    LaunchedEffect(courseId) {
        viewModel.load(courseId)
    }

    // The settings screen sets this before popping back; the in-memory header is then stale.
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
                    val report = effect.report
                    runCatching {
                        val uri = if (savesToPublicDownloads) {
                            ReportExporter.saveToDownloads(context, report)
                        } else {
                            val target = savePicker.pick(report.fileName, report.mimeType) ?: return@launch
                            writeToDocument(context, target) { it.write(report.bytes) }
                            target
                        }
                        ToastManager.showToast("Tersimpan: ${report.fileName}")
                        ReportExporter.share(context, uri, report.mimeType)
                    }.onFailure {
                        if (it is CancellationException) throw it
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

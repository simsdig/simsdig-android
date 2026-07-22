package com.android.feature.lms.ui.teacher.coursedetail

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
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

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                TeacherCourseDetailEffect.NavigateBack -> navController.popBackStack()

                is TeacherCourseDetailEffect.ShowToast ->
                    Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()

                is TeacherCourseDetailEffect.SaveReport -> scope.launch {
                    runCatching {
                        val uri = ReportExporter.saveToDownloads(context, effect.report)
                        Toast.makeText(context, "Tersimpan: ${effect.report.fileName}", Toast.LENGTH_SHORT).show()
                        ReportExporter.share(context, uri, effect.report.mimeType)
                    }.onFailure {
                        Toast.makeText(context, "Gagal menyimpan laporan", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    TeacherCourseDetailContent(
        uiState = uiState,
        onBack = viewModel::back,
        onSelectTab = viewModel::selectTab,
        onRefresh = viewModel::refresh,
        onRequestExport = viewModel::requestExport,
        onDismissExportSheet = viewModel::dismissExportSheet,
        onExportAs = viewModel::exportAs,
        onReorderSection = viewModel::reorderSection,
        modifier = modifier,
    )
}

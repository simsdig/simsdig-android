package com.android.feature.lms.ui.teacher.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.adaptive.contentWidth
import com.android.feature.lms.domain.model.TeacherDashboard
import com.android.feature.lms.ui.components.LmsErrorState
import com.android.feature.lms.ui.components.LmsRowsShimmer
import com.android.feature.lms.ui.teacher.components.ClassMiniRow
import com.android.feature.lms.ui.teacher.components.HeroMetricCard
import com.android.feature.lms.ui.teacher.components.StatTile
import com.android.feature.lms.ui.teacher.components.TeacherBackButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherDashboardContent(
    uiState: TeacherDashboardUiState,
    onBack: () -> Unit,
    onOpenCourse: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Ringkasan", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge) },
                navigationIcon = { TeacherBackButton(onClick = onBack) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { padding ->
        val dashboard = uiState.dashboard
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.isLoading && dashboard == null -> LmsRowsShimmer()

                uiState.error != null && dashboard == null ->
                    LmsErrorState(message = uiState.error, onRetry = onRefresh, modifier = Modifier.fillMaxSize())

                dashboard != null -> PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    DashboardList(dashboard = dashboard, onOpenCourse = onOpenCourse)
                }
            }
        }
    }
}

@Composable
private fun DashboardList(
    dashboard: TeacherDashboard,
    onOpenCourse: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            HeroMetricCard(
                icon = Icons.Filled.Group,
                label = "Total Siswa Diampu",
                value = "${dashboard.totalStudents}",
                metaLine = dashboard.heroMetaLine(),
            )
        }

        item {
            // One capped column for the KPI grid and the "Per Kelas" heading, so they line up with
            // the hero card above and the class rows below — those cap themselves.
            Column(modifier = Modifier.fillMaxWidth().contentWidth()) {
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(icon = Icons.Filled.School, value = dashboard.totalClasses, label = "Kelas", modifier = Modifier.weight(1f))
                    StatTile(icon = Icons.AutoMirrored.Filled.MenuBook, value = dashboard.totalMaterials, label = "Materi", modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(icon = Icons.AutoMirrored.Filled.Assignment, value = dashboard.totalAssignments, label = "Tugas", modifier = Modifier.weight(1f))
                    StatTile(icon = Icons.Filled.Quiz, value = dashboard.totalQuizzes, label = "Kuis", modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "Per Kelas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(10.dp))
            }
        }

        items(dashboard.perClass, key = { it.id }) { course ->
            ClassMiniRow(course = course, onClick = { onOpenCourse(course.id) })
        }

        item { Spacer(Modifier.height(4.dp)) }
    }
}

/**
 * "{n} Kelas • {tahun ajaran}" when every class shares one academic year, otherwise just the class
 * count — the hero card has no single "current semester" to report since a teacher's classes can
 * legitimately span more than one academic year.
 */
private fun TeacherDashboard.heroMetaLine(): String {
    val years = perClass.map { it.academicYear }.filter { it.isNotBlank() }.distinct()
    return when (years.size) {
        1 -> "$totalClasses Kelas  •  ${years.first()}"
        else -> "$totalClasses Kelas"
    }
}

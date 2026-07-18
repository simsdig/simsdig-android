package com.android.feature.lms.ui.courses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.CoreSearchBar
import com.android.feature.lms.ui.components.CourseCard
import com.android.feature.lms.ui.components.CourseGridShimmer
import com.android.feature.lms.ui.components.LmsEmptyState
import com.android.feature.lms.ui.components.LmsErrorState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoursesContent(
    uiState: CoursesUiState,
    onOpenCourse: (String) -> Unit,
    onQueryChange: (String) -> Unit,
    onSubjectFilter: (String?) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Kelas Saya", fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (uiState.courses.isNotEmpty()) {
                CoreSearchBar(
                    query = uiState.query,
                    onQueryChange = onQueryChange,
                    placeholder = "Cari kelas, mapel, atau guru",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                if (uiState.subjects.size > 1) {
                    SubjectFilterRow(
                        subjects = uiState.subjects,
                        selected = uiState.subjectFilter,
                        onSelect = onSubjectFilter,
                    )
                }
            }

            if (uiState.isLoading && uiState.courses.isEmpty()) {
                CourseGridShimmer(Modifier.weight(1f))
            } else {
                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    when {
                        uiState.error != null && uiState.courses.isEmpty() -> CenteredState {
                            LmsErrorState(message = uiState.error!!, onRetry = onRefresh)
                        }

                        uiState.courses.isEmpty() -> CenteredState {
                            LmsEmptyState(
                                icon = Icons.Filled.School,
                                title = "Belum ada kelas",
                                message = "Kelas yang kamu ikuti akan muncul di sini.",
                            )
                        }

                        uiState.isNoResult -> CenteredState {
                            LmsEmptyState(
                                icon = Icons.Filled.SearchOff,
                                title = "Kelas tidak ditemukan",
                                message = "Coba kata kunci atau filter yang lain.",
                            )
                        }

                        else -> LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 320.dp),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            gridItems(uiState.filteredCourses, key = { it.id }) { course ->
                                CourseCard(course = course, onClick = { onOpenCourse(course.id) })
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * A full-size, vertically-scrollable centering wrapper for empty/error states. The scroll container
 * keeps the enclosing [PullToRefreshBox] pull-to-refresh gesture available even when the content
 * itself doesn't fill the viewport.
 */
@Composable
private fun CenteredState(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubjectFilterRow(
    subjects: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text("Semua") },
            )
        }
        items(subjects) { subject ->
            FilterChip(
                selected = selected == subject,
                onClick = { onSelect(if (selected == subject) null else subject) },
                label = { Text(subject) },
                colors = FilterChipDefaults.filterChipColors(),
            )
        }
    }
}

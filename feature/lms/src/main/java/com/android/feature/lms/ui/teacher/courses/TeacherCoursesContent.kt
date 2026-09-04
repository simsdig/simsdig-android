package com.android.feature.lms.ui.teacher.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.CoreSearchBar
import com.android.feature.lms.ui.components.LmsEmptyState
import com.android.feature.lms.ui.components.LmsErrorState
import com.android.feature.lms.ui.components.courseGridColumns
import com.android.feature.lms.ui.teacher.components.TeacherCourseCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherCoursesContent(
    uiState: TeacherCoursesUiState,
    onOpenCourse: (String) -> Unit,
    onOpenDashboard: () -> Unit,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text("Kelas Saya", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                },
                actions = {
                    Box(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                            .clickable(onClick = onOpenDashboard),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(imageVector = Icons.Filled.Insights, contentDescription = "Ringkasan", tint = MaterialTheme.colorScheme.primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (uiState.courses.isNotEmpty()) {
                CoreSearchBar(
                    query = uiState.query,
                    onQueryChange = onQueryChange,
                    placeholder = "Cari kelas, mapel, atau rombel",
                    // No cap of our own: this bar has no trailing filter button, so CoreSearchBar's
                    // own MAX_CONTENT_WIDTH cap already centres the pill correctly on a tablet.
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            if (uiState.isLoading && uiState.courses.isEmpty()) {
                com.android.feature.lms.ui.components.CourseGridShimmer(Modifier.weight(1f))
            } else {
                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    when {
                        uiState.error != null && uiState.courses.isEmpty() -> CenteredState {
                            LmsErrorState(message = uiState.error, onRetry = onRefresh)
                        }

                        uiState.isEmpty -> CenteredState {
                            LmsEmptyState(
                                icon = Icons.Filled.School,
                                title = "Belum ada kelas",
                                message = "Kelas yang kamu ampu akan muncul di sini.",
                            )
                        }

                        uiState.isNoResult -> CenteredState {
                            LmsEmptyState(
                                icon = Icons.Filled.SearchOff,
                                title = "Kelas tidak ditemukan",
                                message = "Coba kata kunci yang lain.",
                            )
                        }

                        else -> LazyVerticalGrid(
                            columns = GridCells.Fixed(courseGridColumns()),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            gridItems(uiState.filteredCourses, key = { it.id }) { course ->
                                TeacherCourseCard(course = course, onClick = { onOpenCourse(course.id) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CenteredState(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

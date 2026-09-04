package com.android.feature.lms.ui.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.feature.lms.ui.components.CourseCard
import com.android.feature.lms.ui.components.CourseGridShimmer
import com.android.feature.lms.ui.components.LmsEmptyState
import com.android.feature.lms.ui.components.LmsErrorState
import com.android.feature.lms.ui.components.courseGridColumns

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoursesContent(
    uiState: CoursesUiState,
    onOpenCourse: (String) -> Unit,
    onQueryChange: (String) -> Unit,
    onSortChange: (CourseSort) -> Unit,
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        // Bounds the search bar AND its sort button as one unit. CoreSearchBar caps
                        // itself at MAX_CONTENT_WIDTH and centres inside whatever width it is given,
                        // so left to fill a tablet's `weight(1f)` slot the pill would float in the
                        // middle with a wide gap before the button. Capping the row instead makes
                        // that inner cap a no-op and keeps the pair together, as on a phone.
                        .contentWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CoreSearchBar(
                        query = uiState.query,
                        onQueryChange = onQueryChange,
                        placeholder = "Cari kelas, mapel, atau guru",
                        modifier = Modifier.weight(1f),
                    )
                    CourseSortButton(sort = uiState.sort, onSortChange = onSortChange)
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

/** Round icon button next to the search bar; opens a dropdown to sort the grid by name or progress. */
@Composable
private fun CourseSortButton(
    sort: CourseSort,
    onSortChange: (CourseSort) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val active = sort != CourseSort.NONE

    Box(modifier = modifier) {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (active) Primary.copy(alpha = 0.12f) else BackgroundPaperLight)
                .border(1.dp, if (active) Primary else DividerLight, CircleShape),
        ) {
            Icon(
                imageVector = Icons.Filled.FilterList,
                contentDescription = "Urutkan kelas",
                tint = if (active) Primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = BackgroundPaperLight,
        ) {
            CourseSortMenuItem("Default", CourseSort.NONE, sort) {
                onSortChange(it)
                expanded = false
            }
            CourseSortMenuItem("Nama (A-Z)", CourseSort.NAME, sort) {
                onSortChange(it)
                expanded = false
            }
            CourseSortMenuItem("Progres tertinggi", CourseSort.PROGRESS, sort) {
                onSortChange(it)
                expanded = false
            }
        }
    }
}

@Composable
private fun CourseSortMenuItem(
    label: String,
    value: CourseSort,
    selected: CourseSort,
    onSelect: (CourseSort) -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = { onSelect(value) },
        trailingIcon = {
            if (value == selected) {
                Icon(imageVector = Icons.Filled.Check, contentDescription = null, tint = Primary)
            }
        },
    )
}

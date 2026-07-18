package com.android.feature.lms.ui.coursedetail

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Forum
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.BorderRadius
import com.android.feature.lms.ui.components.AssignmentRow
import com.android.feature.lms.ui.components.LmsEmptyState
import com.android.feature.lms.ui.components.LmsErrorState
import com.android.feature.lms.ui.components.LmsRowsShimmer
import com.android.feature.lms.ui.components.MaterialRow
import com.android.feature.lms.ui.components.subjectIdentity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailContent(
    uiState: CourseDetailUiState,
    onBack: () -> Unit,
    onSelectTab: (CourseTab) -> Unit,
    onOpenMaterial: (String) -> Unit,
    onOpenAssignment: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val identity = uiState.course?.let { subjectIdentity(it.name, it.subject) }
    val accent = identity?.accent ?: MaterialTheme.colorScheme.primary

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    // The hero carries the subject; the bar names the class so the two don't repeat.
                    Text(
                        text = uiState.course?.className?.ifBlank { null }
                            ?: uiState.course?.name?.ifBlank { null }
                            ?: "Detail Kelas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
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
            if (uiState.course != null && identity != null) {
                CourseHero(
                    course = uiState.course,
                    identity = identity,
                    materials = uiState.materials,
                    onContinue = onOpenMaterial,
                )
            }

            val materialsCount = uiState.materials.takeIf { it.loaded }?.items?.size
            val assignmentsCount = uiState.assignments.takeIf { it.loaded }?.items?.size

            Spacer(Modifier.height(12.dp))

            CourseTabBar(
                selected = uiState.selectedTab,
                materialsCount = materialsCount,
                assignmentsCount = assignmentsCount,
                accent = accent,
                onAccentInk = identity?.onAccent ?: MaterialTheme.colorScheme.onPrimary,
                onSelect = onSelectTab,
            )

            Spacer(Modifier.height(8.dp))

            when (uiState.selectedTab) {
                CourseTab.FORUM -> ForumTab(
                    uiState = uiState,
                    accent = accent,
                    onOpenMaterial = onOpenMaterial,
                    onOpenAssignment = onOpenAssignment,
                    onRefresh = onRefresh,
                )

                CourseTab.MATERIALS -> MaterialsTab(
                    uiState = uiState,
                    accent = accent,
                    onOpenMaterial = onOpenMaterial,
                    onRefresh = onRefresh,
                )

                CourseTab.ASSIGNMENTS -> TabList(
                    data = uiState.assignments,
                    emptyIcon = Icons.AutoMirrored.Filled.Assignment,
                    emptyTitle = "Belum ada tugas",
                    emptyMessage = "Tugas dari guru akan muncul di sini.",
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = onRefresh,
                ) { assignment ->
                    AssignmentRow(assignment = assignment, accent = accent, onClick = { onOpenAssignment(assignment.id) })
                }
            }
        }
    }
}

/**
 * Segmented pill tab selector. Three equal-weight segments so the tabs read centered and evenly
 * distributed across the width, with the active segment filled in the subject accent.
 */
@Composable
private fun CourseTabBar(
    selected: CourseTab,
    materialsCount: Int?,
    assignmentsCount: Int?,
    accent: Color,
    onAccentInk: Color,
    onSelect: (CourseTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(BorderRadius.full))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        CourseTab.entries.forEach { tab ->
            val count = when (tab) {
                CourseTab.FORUM -> null
                CourseTab.MATERIALS -> materialsCount
                CourseTab.ASSIGNMENTS -> assignmentsCount
            }
            val isSelected = tab == selected
            val segmentColor by animateColorAsState(
                targetValue = if (isSelected) accent else Color.Transparent,
                label = "tabSegment",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(BorderRadius.full))
                    .background(segmentColor)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (count != null) "${tab.label} $count" else tab.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isSelected) onAccentInk else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * The Classroom-style stream: outstanding work first, then every material and assignment merged
 * newest-first.
 *
 * There is no announcements endpoint, so this is synthesized from the two lists the course already
 * fetches — which is why the ViewModel loads both up front instead of per tab.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ForumTab(
    uiState: CourseDetailUiState,
    accent: androidx.compose.ui.graphics.Color,
    onOpenMaterial: (String) -> Unit,
    onOpenAssignment: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    if (uiState.isFeedLoading && uiState.feed.isEmpty()) {
        LmsRowsShimmer()
        return
    }

    val feed = uiState.feed
    val outstanding = uiState.outstanding
    val error = uiState.feedError

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                error != null -> item {
                    Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                        LmsErrorState(message = error, onRetry = onRefresh)
                    }
                }

                feed.isEmpty() -> item {
                    Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                        LmsEmptyState(
                            icon = Icons.Filled.Forum,
                            title = "Belum ada aktivitas",
                            message = "Materi dan tugas dari guru akan muncul di sini.",
                        )
                    }
                }

                else -> {
                    if (outstanding.isNotEmpty()) {
                        item(key = "outstanding") {
                            OutstandingCard(
                                assignments = outstanding,
                                accent = accent,
                                onOpenAssignment = onOpenAssignment,
                            )
                        }
                    }

                    items(feed, key = { it.id }) { post ->
                        FeedPost(
                            item = post,
                            accent = accent,
                            onOpenMaterial = onOpenMaterial,
                            onOpenAssignment = onOpenAssignment,
                        )
                    }

                    item { Spacer(Modifier.height(4.dp)) }
                }
            }
        }
    }
}

/** Materials in their teacher-assigned topic buckets — Classroom's "Tugas Kelas" grouping. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaterialsTab(
    uiState: CourseDetailUiState,
    accent: androidx.compose.ui.graphics.Color,
    onOpenMaterial: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    val data = uiState.materials
    if (data.isLoading && data.items.isEmpty()) {
        LmsRowsShimmer()
        return
    }

    val groups = uiState.materialsByTopic

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                data.error != null && data.items.isEmpty() -> item {
                    Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                        LmsErrorState(message = data.error, onRetry = onRefresh)
                    }
                }

                data.items.isEmpty() -> item {
                    Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                        LmsEmptyState(
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            title = "Belum ada materi",
                            message = "Materi dari guru akan muncul di sini.",
                        )
                    }
                }

                else -> {
                    groups.forEach { (topic, materials) ->
                        // A single untitled bucket means the teacher never used topics — showing a
                        // lone "Lainnya" header over the whole list would be noise.
                        if (topic != null || groups.size > 1) {
                            item(key = "topic-${topic ?: "__none__"}") {
                                TopicHeader(title = topic ?: "Lainnya", accent = accent)
                            }
                        }
                        items(materials, key = { it.id }) { material ->
                            MaterialRow(
                                material = material,
                                accent = accent,
                                onClick = { onOpenMaterial(material.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopicHeader(title: String, accent: androidx.compose.ui.graphics.Color) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = accent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> TabList(
    data: TabData<T>,
    emptyIcon: ImageVector,
    emptyTitle: String,
    emptyMessage: String,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    itemContent: @Composable (T) -> Unit,
) {
    // Initial load shows a skeleton; once loaded, the list is pull-to-refreshable in every state.
    if (data.isLoading && data.items.isEmpty()) {
        LmsRowsShimmer()
        return
    }
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                data.error != null && data.items.isEmpty() -> item {
                    Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                        LmsErrorState(message = data.error, onRetry = onRefresh)
                    }
                }

                data.items.isEmpty() -> item {
                    Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                        LmsEmptyState(icon = emptyIcon, title = emptyTitle, message = emptyMessage)
                    }
                }

                else -> {
                    items(data.items) { item ->
                        itemContent(item)
                    }
                }
            }
        }
    }
}

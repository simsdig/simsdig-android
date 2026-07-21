package com.android.feature.lms.ui.coursedetail

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.BorderRadius
import com.android.feature.lms.domain.model.CourseDetail
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.ui.components.AssignmentRow
import com.android.feature.lms.ui.components.LmsEmptyState
import com.android.feature.lms.ui.components.LmsErrorState
import com.android.feature.lms.ui.components.LmsRowsShimmer
import com.android.feature.lms.ui.components.MaterialRow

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
    val accent = MaterialTheme.colorScheme.primary
    val assignmentsCount = uiState.assignments.takeIf { it.loaded }?.items?.size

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
        val course = uiState.course
        if (course == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                LmsRowsShimmer()
            }
            return@Scaffold
        }

        when (uiState.selectedTab) {
            CourseTab.FORUM -> ForumTab(
                course = course,
                uiState = uiState,
                accent = accent,
                assignmentsCount = assignmentsCount,
                onOpenMaterial = onOpenMaterial,
                onOpenAssignment = onOpenAssignment,
                onSelectTab = onSelectTab,
                onRefresh = onRefresh,
                modifier = Modifier.padding(padding),
            )

            CourseTab.MATERIALS -> MaterialsTab(
                course = course,
                uiState = uiState,
                accent = accent,
                assignmentsCount = assignmentsCount,
                onOpenMaterial = onOpenMaterial,
                onSelectTab = onSelectTab,
                onRefresh = onRefresh,
                modifier = Modifier.padding(padding),
            )

            CourseTab.ASSIGNMENTS -> AssignmentsTab(
                course = course,
                uiState = uiState,
                accent = accent,
                assignmentsCount = assignmentsCount,
                onOpenMaterial = onOpenMaterial,
                onOpenAssignment = onOpenAssignment,
                onSelectTab = onSelectTab,
                onRefresh = onRefresh,
                modifier = Modifier.padding(padding),
            )
        }
    }
}

/**
 * Hero + tab pill, prepended to whichever tab's `LazyColumn` is on screen so the header scrolls
 * away with the rest of the content instead of staying fixed. The tab bar is a sticky header: it
 * scrolls off with the hero, then pins to the top once it reaches it.
 */
private fun LazyListScope.courseOverviewHeader(
    course: CourseDetail,
    materials: TabData<Material>,
    assignmentsCount: Int?,
    listState: LazyListState,
    onContinue: (String) -> Unit,
    selectedTab: CourseTab,
    accent: Color,
    onSelectTab: (CourseTab) -> Unit,
) {
    item(key = "hero") {
        CourseHero(
            course = course,
            materials = materials,
            assignmentsCount = assignmentsCount,
            onContinue = onContinue,
            listState = listState,
        )
    }
    stickyHeader(key = "tabbar") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
        ) {
            Spacer(Modifier.height(12.dp))
            CourseTabBar(
                selected = selectedTab,
                accent = accent,
                onAccentInk = MaterialTheme.colorScheme.onPrimary,
                onSelect = onSelectTab,
            )
            Spacer(Modifier.height(8.dp))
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
                    text = tab.label,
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
@Composable
private fun ForumTab(
    course: CourseDetail,
    uiState: CourseDetailUiState,
    accent: Color,
    assignmentsCount: Int?,
    onOpenMaterial: (String) -> Unit,
    onOpenAssignment: (String) -> Unit,
    onSelectTab: (CourseTab) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val feed = uiState.feed
    val outstanding = uiState.outstanding
    val error = uiState.feedError
    val isLoading = uiState.isFeedLoading && feed.isEmpty()

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            courseOverviewHeader(
                course = course,
                materials = uiState.materials,
                assignmentsCount = assignmentsCount,
                listState = listState,
                onContinue = onOpenMaterial,
                selectedTab = CourseTab.FORUM,
                accent = accent,
                onSelectTab = onSelectTab,
            )

            when {
                isLoading -> item { LmsRowsShimmer() }

                error != null -> item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                        LmsErrorState(message = error, onRetry = onRefresh)
                    }
                }

                feed.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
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
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }

                    items(feed, key = { it.id }) { post ->
                        FeedPost(
                            item = post,
                            accent = accent,
                            onOpenMaterial = onOpenMaterial,
                            onOpenAssignment = onOpenAssignment,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }

                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

/** Materials in their teacher-assigned topic buckets — Classroom's "Tugas Kelas" grouping. */
@Composable
private fun MaterialsTab(
    course: CourseDetail,
    uiState: CourseDetailUiState,
    accent: Color,
    assignmentsCount: Int?,
    onOpenMaterial: (String) -> Unit,
    onSelectTab: (CourseTab) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val data = uiState.materials
    val groups = uiState.materialsByTopic
    val isLoading = data.isLoading && data.items.isEmpty()

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            courseOverviewHeader(
                course = course,
                materials = data,
                assignmentsCount = assignmentsCount,
                listState = listState,
                onContinue = onOpenMaterial,
                selectedTab = CourseTab.MATERIALS,
                accent = accent,
                onSelectTab = onSelectTab,
            )

            when {
                isLoading -> item { LmsRowsShimmer() }

                data.error != null && data.items.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                        LmsErrorState(message = data.error, onRetry = onRefresh)
                    }
                }

                data.items.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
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
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }

                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun TopicHeader(title: String, accent: Color) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = accent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

/** Assignment list — the tab iOS hasn't built yet (deferred on their side), kept as-is on Android. */
@Composable
private fun AssignmentsTab(
    course: CourseDetail,
    uiState: CourseDetailUiState,
    accent: Color,
    assignmentsCount: Int?,
    onOpenMaterial: (String) -> Unit,
    onOpenAssignment: (String) -> Unit,
    onSelectTab: (CourseTab) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val data = uiState.assignments
    val isLoading = data.isLoading && data.items.isEmpty()

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            courseOverviewHeader(
                course = course,
                materials = uiState.materials,
                assignmentsCount = assignmentsCount,
                listState = listState,
                onContinue = onOpenMaterial,
                selectedTab = CourseTab.ASSIGNMENTS,
                accent = accent,
                onSelectTab = onSelectTab,
            )

            when {
                isLoading -> item { LmsRowsShimmer() }

                data.error != null && data.items.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                        LmsErrorState(message = data.error, onRetry = onRefresh)
                    }
                }

                data.items.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                        LmsEmptyState(
                            icon = Icons.AutoMirrored.Filled.Assignment,
                            title = "Belum ada tugas",
                            message = "Tugas dari guru akan muncul di sini.",
                        )
                    }
                }

                else -> {
                    items(data.items, key = { it.id }) { assignment ->
                        AssignmentRow(
                            assignment = assignment,
                            accent = accent,
                            onClick = { onOpenAssignment(assignment.id) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }

                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

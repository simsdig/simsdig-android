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
import androidx.compose.material.icons.automirrored.filled.MenuBook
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BorderRadius
import com.android.feature.lms.ui.components.CourseCoverBanner
import com.android.feature.lms.ui.components.LmsEmptyState
import com.android.feature.lms.ui.components.LmsErrorState
import com.android.feature.lms.ui.components.LmsRowsShimmer

/**
 * Number of items [overviewTabBody]/the header emit before the classwork sections start in the
 * Pembelajaran tab's LazyColumn — must stay in sync with [ClassworkTab] below, since the topic
 * jump menu scrolls to `CLASSWORK_HEADER_ITEMS + sectionIndex`.
 */
private const val CLASSWORK_HEADER_ITEMS = 3 // hero + sticky tab bar + "Materi Kelas" title

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailContent(
    uiState: CourseDetailUiState,
    onBack: () -> Unit,
    onSelectTab: (CourseTab) -> Unit,
    onOpenMaterial: (String) -> Unit,
    onOpenAssignment: (String) -> Unit,
    onOpenQuiz: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    // Shared across both tabs (not re-created per tab) so switching tabs keeps whatever scroll
    // position was active, and the shared hero's scroll-linked zoom stays consistent either way.
    val listState = rememberLazyListState()
    // Set by a topic-menu tap on Ringkasan; consumed by ClassworkTab once it's on screen.
    var pendingTopicScroll by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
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
            CourseTab.OVERVIEW -> OverviewTab(
                uiState = uiState,
                accent = accent,
                listState = listState,
                onOpenMaterial = onOpenMaterial,
                onOpenAssignment = onOpenAssignment,
                onOpenQuiz = onOpenQuiz,
                onSelectTab = onSelectTab,
                onOpenTopic = { topicId ->
                    pendingTopicScroll = topicId
                    onSelectTab(CourseTab.CLASSWORK)
                },
                onRefresh = onRefresh,
                modifier = Modifier.padding(padding),
            )

            CourseTab.CLASSWORK -> ClassworkTab(
                uiState = uiState,
                accent = accent,
                listState = listState,
                pendingTopicScroll = pendingTopicScroll,
                onScrolledToTopic = { pendingTopicScroll = null },
                onOpenMaterial = onOpenMaterial,
                onOpenAssignment = onOpenAssignment,
                onOpenQuiz = onOpenQuiz,
                onSelectTab = onSelectTab,
                onRefresh = onRefresh,
                modifier = Modifier.padding(padding),
            )
        }
    }
}

/**
 * Hero + tab pill, prepended to whichever tab's `LazyColumn` is on screen so the cover scrolls
 * away with the rest of the content instead of staying fixed. The tab bar is a sticky header: it
 * scrolls off with the hero, then pins to the top once it reaches it.
 */
private fun LazyListScope.courseOverviewHeader(
    coverImage: String,
    status: String,
    selectedTab: CourseTab,
    accent: Color,
    onSelectTab: (CourseTab) -> Unit,
) {
    item(key = "hero") {
        CourseCoverBanner(coverImage = coverImage, status = status)
    }
    stickyHeader(key = "tabbar") {
        // The opaque backing stays full width — it is what stops scrolled content showing through
        // the pinned header — while the pill itself is capped, in line with the body below it.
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
                modifier = Modifier.contentWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Segmented pill tab selector: Ringkasan | Pembelajaran (iOS parity — no Forum). */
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

/** Ringkasan: title/status/"Diampu oleh", about, stat row, and the Topik jump menu. */
@Composable
private fun OverviewTab(
    uiState: CourseDetailUiState,
    accent: Color,
    listState: LazyListState,
    onOpenMaterial: (String) -> Unit,
    onOpenAssignment: (String) -> Unit,
    onOpenQuiz: (String) -> Unit,
    onSelectTab: (CourseTab) -> Unit,
    onOpenTopic: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val course = uiState.course ?: return
    val materialsCount = uiState.materials.takeIf { it.loaded }?.items?.size
    val assignmentsCount = uiState.assignments.takeIf { it.loaded }?.items?.size

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            courseOverviewHeader(
                coverImage = course.coverImage,
                status = course.status,
                selectedTab = CourseTab.OVERVIEW,
                accent = accent,
                onSelectTab = onSelectTab,
            )

            overviewTabBody(
                course = course,
                materialsCount = materialsCount,
                assignmentsCount = assignmentsCount,
                quizzesCount = uiState.quizzesCount,
                sections = uiState.classworkSections,
                onOpenTopic = onOpenTopic,
                onContinue = { item ->
                    when (item) {
                        is ClassworkItem.MaterialWork -> onOpenMaterial(item.material.id)
                        is ClassworkItem.AssignmentWork -> onOpenAssignment(item.assignment.id)
                        is ClassworkItem.QuizWork -> onOpenQuiz(item.quiz.id)
                    }
                },
            )

            item(key = "overview-bottom-space") { Spacer(Modifier.height(48.dp)) }
        }
    }
}

/** Pembelajaran: Materi + Tugas merged into one topic-grouped list — iOS's classwork tab. */
@Composable
private fun ClassworkTab(
    uiState: CourseDetailUiState,
    accent: Color,
    listState: LazyListState,
    pendingTopicScroll: String?,
    onScrolledToTopic: () -> Unit,
    onOpenMaterial: (String) -> Unit,
    onOpenAssignment: (String) -> Unit,
    onOpenQuiz: (String) -> Unit,
    onSelectTab: (CourseTab) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val course = uiState.course ?: return
    val sections = uiState.classworkSections
    val isLoading = uiState.isClassworkLoading && sections.isEmpty()
    val error = uiState.classworkError

    LaunchedEffect(pendingTopicScroll, sections) {
        val targetId = pendingTopicScroll ?: return@LaunchedEffect
        val index = sections.indexOfFirst { it.id == targetId }
        if (index >= 0) {
            listState.animateScrollToItem(CLASSWORK_HEADER_ITEMS + index)
            onScrolledToTopic()
        }
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            courseOverviewHeader(
                coverImage = course.coverImage,
                status = course.status,
                selectedTab = CourseTab.CLASSWORK,
                accent = accent,
                onSelectTab = onSelectTab,
            )

            item(key = "classwork-title") {
                Text(
                    text = "Materi Kelas",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    // Capped like the topic cards below, so the heading keeps sitting on their
                    // left edge instead of drifting off to the side of them on a tablet.
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .contentWidth(),
                )
            }

            when {
                isLoading -> item { LmsRowsShimmer() }

                error != null -> item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                        LmsErrorState(message = error, onRetry = onRefresh)
                    }
                }

                sections.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                        LmsEmptyState(
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            title = "Belum ada materi",
                            message = "Materi dan tugas dari guru akan muncul di sini.",
                        )
                    }
                }

                else -> {
                    items(sections, key = { it.id }) { section ->
                        ClassworkSectionCard(
                            section = section,
                            onOpenMaterial = onOpenMaterial,
                            onOpenAssignment = onOpenAssignment,
                            onOpenQuiz = onOpenQuiz,
                            // Per item, not on the LazyColumn: the cover banner above stays
                            // full-bleed while the topic cards are capped.
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .contentWidth(),
                        )
                    }

                    item(key = "classwork-bottom-space") { Spacer(Modifier.height(48.dp)) }
                }
            }
        }
    }
}

package com.android.feature.lms.ui.teacher.coursedetail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.lms.domain.model.CourseMember
import com.android.feature.lms.domain.model.CourseProgressReport
import com.android.feature.lms.domain.model.CourseTeacher
import com.android.feature.lms.domain.model.Gradebook
import com.android.feature.lms.domain.model.GradebookRow
import com.android.feature.lms.domain.model.ProgressTotals
import com.android.feature.lms.domain.model.ReportKind
import com.android.feature.lms.domain.model.TeacherCourseDetail
import com.android.feature.lms.ui.components.LmsEmptyState
import com.android.feature.lms.ui.components.LmsErrorState
import com.android.feature.lms.ui.components.LmsRowsShimmer
import com.android.feature.lms.ui.coursedetail.ClassworkItem
import com.android.feature.lms.ui.coursedetail.ClassworkSection
import com.android.feature.lms.ui.coursedetail.ClassworkSectionList
import com.android.feature.lms.ui.teacher.components.ExportFormatSheet
import com.android.feature.lms.ui.teacher.components.GradebookStudentCard
import com.android.feature.lms.ui.teacher.components.MemberAvatar
import com.android.feature.lms.ui.teacher.components.MemberRow
import com.android.feature.lms.ui.teacher.components.MoveToTopicSheet
import com.android.feature.lms.ui.teacher.components.StatTile
import com.android.feature.lms.ui.teacher.components.TeacherBackButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherCourseDetailContent(
    uiState: TeacherCourseDetailUiState,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectTab: (TeacherCourseTab) -> Unit,
    onRefresh: () -> Unit,
    onRequestExport: (ReportKind) -> Unit,
    onDismissExportSheet: () -> Unit,
    onExportAs: (String) -> Unit,
    onReorderSection: (ClassworkSection, List<ClassworkItem>) -> Unit,
    onReorderSections: (List<ClassworkSection>) -> Unit,
    onMoveClasswork: (ClassworkItem, ClassworkSection, ClassworkSection, Boolean) -> Unit,
    onRequestMoveToTopic: (ClassworkItem, ClassworkSection) -> Unit,
    onConfirmMoveToTopic: (topicId: String, title: String) -> Unit,
    onDismissMoveSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = uiState.course?.course?.title?.ifBlank { null } ?: "Detail Kelas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { TeacherBackButton(onClick = onBack) },
                actions = {
                    if (uiState.course != null) {
                        IconButton(onClick = onOpenSettings) {
                            Icon(imageVector = Icons.Filled.Settings, contentDescription = "Pengaturan Kelas")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
        floatingActionButton = {
            val kind = when (uiState.selectedTab) {
                TeacherCourseTab.GRADES -> ReportKind.GRADEBOOK
                else -> null
            }
            if (kind != null) {
                FloatingActionButton(
                    onClick = { onRequestExport(kind) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                ) {
                    if (uiState.isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.height(24.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(Icons.Filled.Download, contentDescription = "Ekspor")
                    }
                }
            }
        },
    ) { padding ->
        // Each tab owns a single LazyColumn starting with the shared cover+tab-bar header — the
        // photo scrolls away like normal content while the tab bar sticks to the top, instead of
        // both sitting as fixed chrome above the scrollable body.
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (uiState.selectedTab) {
                TeacherCourseTab.SUMMARY -> SummaryTab(
                    isLoading = uiState.isLoadingHeader,
                    error = uiState.headerError,
                    course = uiState.course,
                    selectedTab = uiState.selectedTab,
                    isRefreshing = uiState.isRefreshing,
                    onSelectTab = onSelectTab,
                    onRetry = onRefresh,
                )

                TeacherCourseTab.MEMBERS -> MembersTab(
                    tab = uiState.members,
                    course = uiState.course,
                    selectedTab = uiState.selectedTab,
                    isRefreshing = uiState.isRefreshing,
                    onSelectTab = onSelectTab,
                    onRetry = onRefresh,
                )

                TeacherCourseTab.MATERIALS -> MaterialsTab(
                    course = uiState.course,
                    sections = uiState.classworkSections,
                    isLoading = uiState.isClassworkLoading,
                    error = uiState.classworkError,
                    canReorder = uiState.canReorderClasswork,
                    selectedTab = uiState.selectedTab,
                    isRefreshing = uiState.isRefreshing,
                    onSelectTab = onSelectTab,
                    onRetry = onRefresh,
                    onReorderSection = onReorderSection,
                    onReorderSections = onReorderSections,
                    onMoveClasswork = onMoveClasswork,
                    onRequestMoveToTopic = onRequestMoveToTopic,
                )

                TeacherCourseTab.GRADES -> GradesTab(
                    tab = uiState.gradebook,
                    progressTab = uiState.progress,
                    course = uiState.course,
                    selectedTab = uiState.selectedTab,
                    isRefreshing = uiState.isRefreshing,
                    onSelectTab = onSelectTab,
                    onRetry = onRefresh,
                )
            }
        }
    }

    if (uiState.exportSheetFor != null) {
        ExportFormatSheet(onDismiss = onDismissExportSheet, onSelect = onExportAs)
    }

    if (uiState.moveSheetTarget != null) {
        MoveToTopicSheet(
            topics = uiState.topics.data.orEmpty(),
            currentTopicId = uiState.moveSheetTarget.from.id,
            onDismiss = onDismissMoveSheet,
            onSelect = onConfirmMoveToTopic,
        )
    }
}

@Composable
private fun SummaryTab(
    isLoading: Boolean,
    error: String?,
    course: TeacherCourseDetail?,
    selectedTab: TeacherCourseTab,
    isRefreshing: Boolean,
    onSelectTab: (TeacherCourseTab) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PullToRefreshBox(isRefreshing = isRefreshing, onRefresh = onRetry, modifier = modifier.fillMaxSize()) {
        // Same contentPadding/verticalArrangement as the other three tabs' LazyColumns — otherwise
        // the header (cover image + tab bar) sits at a different vertical offset on this tab than
        // on Anggota/Progres/Nilai, and switching tabs visibly jumps the image/tab bar by a few dp.
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            teacherCourseHeader(course = course, selectedTab = selectedTab, onSelectTab = onSelectTab)

            when {
                isLoading && course == null -> item { LmsRowsShimmer(modifier = Modifier.fillParentMaxSize()) }
                error != null && course == null -> item {
                    LmsErrorState(message = error, onRetry = onRetry, modifier = Modifier.fillParentMaxSize())
                }

                course != null -> {
                    item { TeacherCourseHero(course = course) }

                    if (course.teachers.isNotEmpty()) {
                        item {
                            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).contentWidth()) {
                                Text("Pengajar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    course.teachers.forEach { teacher -> TeacherRow(teacher) }
                                }
                            }
                        }
                    }

                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun TeacherRow(teacher: CourseTeacher) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, DividerLight, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MemberAvatar(imageUrl = teacher.image)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(teacher.name.ifBlank { "-" }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                if (teacher.isOwner) "Pengampu Utama" else "Co-Guru",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondaryLight,
            )
        }
        if (teacher.isOwner) {
            Box(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text("Utama", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun MembersTab(
    tab: TabData<List<CourseMember>>,
    course: TeacherCourseDetail?,
    selectedTab: TeacherCourseTab,
    isRefreshing: Boolean,
    onSelectTab: (TeacherCourseTab) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val members = tab.data.orEmpty()
    var query by rememberSaveable { mutableStateOf("") }
    var nameSort by rememberSaveable { mutableStateOf(NameSort.NONE) }
    // Members can carry a different home class than the course's own rombel (co-taught/mixed
    // classes), so filtering by rombel — not just searching by name — is a real, useful narrowing.
    var selectedRombel by rememberSaveable { mutableStateOf<String?>(null) }

    val rombelOptions = remember(members) {
        members.map { it.rombel }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val filteredMembers = remember(members, query, selectedRombel, nameSort) {
        val q = query.trim()
        val filtered = members.filter { member ->
            val matchesQuery = q.isBlank() || listOf(member.name, member.nisn).any { it.contains(q, ignoreCase = true) }
            val matchesRombel = selectedRombel == null || member.rombel == selectedRombel
            matchesQuery && matchesRombel
        }
        when (nameSort) {
            NameSort.NONE -> filtered
            NameSort.AZ -> filtered.sortedBy { it.name.lowercase() }
            NameSort.ZA -> filtered.sortedByDescending { it.name.lowercase() }
        }
    }
    val showSearch = tab.loaded && members.isNotEmpty()

    PullToRefreshBox(isRefreshing = isRefreshing, onRefresh = onRetry, modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            teacherCourseHeader(
                course = course,
                selectedTab = selectedTab,
                onSelectTab = onSelectTab,
                stickyExtra = if (showSearch) {
                    {
                        Row(
                            // Capped as one unit: CoreSearchBar bounds and centres itself, so
                            // filling a tablet's `weight(1f)` slot would leave the pill floating
                            // with a gap before the filter button. Bounding the row instead makes
                            // that inner cap a no-op and keeps the pair together, as on a phone.
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                                .contentWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CoreSearchBar(
                                query = query,
                                onQueryChange = { query = it },
                                placeholder = "Cari nama atau NISN siswa",
                                modifier = Modifier.weight(1f),
                            )
                            MemberFilterButton(
                                nameSort = nameSort,
                                onNameSortChange = { nameSort = it },
                                rombelOptions = rombelOptions,
                                selectedRombel = selectedRombel,
                                onRombelChange = { selectedRombel = it },
                            )
                        }
                    }
                } else {
                    null
                },
            )

            when {
                tab.isLoading && !tab.loaded -> item { LmsRowsShimmer(modifier = Modifier.fillParentMaxSize()) }
                tab.error != null && members.isEmpty() -> item {
                    LmsErrorState(message = tab.error, onRetry = onRetry, modifier = Modifier.fillParentMaxSize())
                }
                members.isEmpty() && tab.loaded -> item {
                    LmsEmptyState(
                        icon = Icons.Filled.Group,
                        title = "Belum ada anggota",
                        message = "Siswa yang terdaftar akan muncul di sini.",
                        modifier = Modifier.fillParentMaxSize(),
                    )
                }
                filteredMembers.isEmpty() -> item {
                    LmsEmptyState(
                        icon = Icons.Filled.SearchOff,
                        title = "Siswa tidak ditemukan",
                        message = "Coba kata kunci atau filter yang lain.",
                        modifier = Modifier.fillParentMaxSize(),
                    )
                }

                else -> items(filteredMembers, key = { it.id }) { member ->
                    MemberRow(member = member, modifier = Modifier.padding(horizontal = 20.dp))
                }
            }
        }
    }
}

/** Threshold shared with [StudentProgressRow]'s own color banding — below this, a student surfaces in "Perlu Perhatian" first. */
private const val NeedsAttentionThreshold = 30

/**
 * Materi + Tugas merged into one topic-grouped list — iOS's Pembelajaran tab, teacher variant: no
 * per-row completion dot, deadlines always neutral (never "Terlambat"), and long-press drag-to-reorder
 * for the course's owner/co-teacher (`canReorder`) — both within a topic's items and, via
 * [ClassworkSectionList], across topics themselves. Rows don't navigate anywhere yet — Android has no
 * teacher-facing material/assignment detail screen (the student ones carry submission UI that doesn't
 * belong here).
 */
@Composable
private fun MaterialsTab(
    course: TeacherCourseDetail?,
    sections: List<ClassworkSection>,
    isLoading: Boolean,
    error: String?,
    canReorder: Boolean,
    selectedTab: TeacherCourseTab,
    isRefreshing: Boolean,
    onSelectTab: (TeacherCourseTab) -> Unit,
    onRetry: () -> Unit,
    onReorderSection: (ClassworkSection, List<ClassworkItem>) -> Unit,
    onReorderSections: (List<ClassworkSection>) -> Unit,
    onMoveClasswork: (ClassworkItem, ClassworkSection, ClassworkSection, Boolean) -> Unit,
    onRequestMoveToTopic: (ClassworkItem, ClassworkSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    PullToRefreshBox(isRefreshing = isRefreshing, onRefresh = onRetry, modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            teacherCourseHeader(course = course, selectedTab = selectedTab, onSelectTab = onSelectTab)

            item {
                Text(
                    text = "Materi Kelas",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    // Capped with the topic cards below so the heading keeps their left edge.
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .contentWidth(),
                )
            }

            when {
                isLoading && sections.isEmpty() -> item { LmsRowsShimmer(modifier = Modifier.fillParentMaxSize()) }

                error != null && sections.isEmpty() -> item {
                    LmsErrorState(message = error, onRetry = onRetry, modifier = Modifier.fillParentMaxSize())
                }

                sections.isEmpty() -> item {
                    LmsEmptyState(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        title = "Belum ada materi",
                        message = "Materi dan tugas yang kamu buat akan muncul di sini.",
                        modifier = Modifier.fillParentMaxSize(),
                    )
                }

                else -> {
                    item {
                        ClassworkSectionList(
                            sections = sections,
                            onOpenMaterial = {},
                            onOpenAssignment = {},
                            isTeacher = true,
                            canReorderItems = canReorder,
                            canReorderSections = canReorder,
                            onReorderItems = onReorderSection,
                            onReorderSections = onReorderSections,
                            onMoveItemToSection = onMoveClasswork,
                            onRequestMoveToTopic = onRequestMoveToTopic,
                            // Bounded, drag-to-reorder included: the gesture is measured in
                            // vertical offsets, so a narrower column changes nothing about it — it
                            // only stops a one-line topic row spanning a whole tablet.
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .contentWidth(),
                        )
                    }

                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

/**
 * Section heading on the Nilai tab. Capped in the component, so all four headings line up with the
 * student cards under them at every width instead of each call site repeating it.
 *
 * `fillMaxWidth` before the cap is load-bearing, not decoration: `contentWidth` centres its child
 * at the width the child measured, so a wrap-content label would come out in the middle of the
 * screen rather than on the left edge of the capped column. Filling first makes the label exactly
 * as wide as that column, and the text starts where the cards start.
 */
@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = TextSecondaryLight,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp)
            .contentWidth(),
    )
}

private enum class GradeSort { NONE, HIGHEST, LOWEST }

@Composable
private fun GradesTab(
    tab: TabData<Gradebook>,
    progressTab: TabData<CourseProgressReport>,
    course: TeacherCourseDetail?,
    selectedTab: TeacherCourseTab,
    isRefreshing: Boolean,
    onSelectTab: (TeacherCourseTab) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gradebook = tab.data
    val report = progressTab.data
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(GradeSort.NONE) }

    val progressByStudent = remember(report) { report?.rows.orEmpty().associateBy { it.student.id } }
    val progressTotals = report?.totals ?: ProgressTotals()

    val filtered = remember(gradebook?.rows, query) {
        val rows = gradebook?.rows.orEmpty()
        val q = query.trim()
        if (q.isBlank()) {
            rows
        } else {
            rows.filter { row -> listOf(row.student.name, row.student.nisn).any { it.contains(q, ignoreCase = true) } }
        }
    }
    val sortedRows = remember(filtered, sort) {
        when (sort) {
            GradeSort.NONE -> filtered
            // Ungraded students (no average yet) always sort last regardless of direction —
            // "belum dinilai" isn't meaningfully the highest or the lowest score.
            GradeSort.HIGHEST -> filtered.sortedWith(compareBy<GradebookRow> { it.average == null }.thenByDescending { it.average })
            GradeSort.LOWEST -> filtered.sortedWith(compareBy<GradebookRow> { it.average == null }.thenBy { it.average })
        }
    }

    // Only shown once there's actually a roster to search/sort — pinning an empty search bar over a
    // loading spinner or an error state would be misleading.
    val showSearch = gradebook != null && gradebook.rows.isNotEmpty() && gradebook.items.isNotEmpty()

    PullToRefreshBox(isRefreshing = isRefreshing, onRefresh = onRetry, modifier = modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        teacherCourseHeader(
            course = course,
            selectedTab = selectedTab,
            onSelectTab = onSelectTab,
            stickyExtra = if (showSearch) {
                {
                    Row(
                        // Capped as one unit, for the same reason as the Anggota tab's.
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .contentWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CoreSearchBar(
                            query = query,
                            onQueryChange = { query = it },
                            placeholder = "Cari nama atau NISN siswa",
                            modifier = Modifier.weight(1f),
                        )
                        GradeFilterButton(sort = sort, onSortChange = { sort = it })
                    }
                }
            } else {
                null
            },
        )

        // Class-wide totals from the progress report — a quiet aggregate above the roster. Each
        // student's own progress no longer gets a separate list; it now lives inside their Nilai
        // card below (see GradebookStudentCard), opened via the same dropdown as their scores.
        when {
            progressTab.isLoading && !progressTab.loaded -> item { LmsRowsShimmer(count = 3) }
            report != null && report.rows.isNotEmpty() -> {
                item { SectionLabel("Ringkasan Kelas", modifier = Modifier.padding(horizontal = 20.dp)) }
                item {
                    // The row is capped, not each tile: the three keep splitting it equally.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .contentWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatTile(icon = Icons.AutoMirrored.Filled.MenuBook, value = report.totals.materials, label = "Materi", modifier = Modifier.weight(1f))
                        StatTile(icon = Icons.Filled.Quiz, value = report.totals.quizzes, label = "Kuis", modifier = Modifier.weight(1f))
                        StatTile(icon = Icons.AutoMirrored.Filled.Assignment, value = report.totals.assignments, label = "Tugas", modifier = Modifier.weight(1f))
                    }
                }
                item {
                    HorizontalDivider(
                        color = DividerLight,
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .contentWidth(),
                    )
                }
            }
            // Loading/error/empty progress states are otherwise skipped here — the gradebook below
            // is this tab's primary content and shouldn't be blocked by a secondary data source.
        }

        item { SectionLabel("Nilai", modifier = Modifier.padding(horizontal = 20.dp)) }

        when {
            tab.isLoading && !tab.loaded -> item { LmsRowsShimmer() }
            tab.error != null && gradebook == null -> item {
                LmsErrorState(message = tab.error, onRetry = onRetry, modifier = Modifier.fillMaxWidth())
            }
            gradebook != null && gradebook.rows.isEmpty() -> item {
                LmsEmptyState(
                    icon = Icons.Filled.Grade,
                    title = "Belum ada nilai",
                    message = "Nilai kuis dan tugas siswa akan muncul di sini.",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            gradebook != null && gradebook.items.isEmpty() -> item {
                LmsEmptyState(
                    icon = Icons.Filled.Grade,
                    title = "Belum ada kuis atau tugas",
                    message = "Nilai akan muncul di sini setelah ada kuis atau tugas untuk dinilai.",
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            gradebook != null -> {
                if (sortedRows.isEmpty()) {
                    item {
                        LmsEmptyState(
                            icon = Icons.Filled.SearchOff,
                            title = "Siswa tidak ditemukan",
                            message = "Coba kata kunci yang lain.",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    // Only group by "needs attention" under the default order — once a teacher picks
                    // an explicit score sort, that ordering should win instead of being overridden by
                    // a progress-based regrouping. Rows with no matching progress row (report still
                    // loading, or roster mismatch) never count as needing attention.
                    // A LazyColumn key MUST be unique or Compose throws and takes the screen down —
                    // so the row's position, not its student id, is what guarantees uniqueness here.
                    // A blank or repeated id is a data problem to fix at the mapper (it once made
                    // every key collapse to "grade-"), never something the UI should crash over.
                    val keyed = sortedRows.mapIndexed { index, row -> "grade-$index-${row.student.id}" to row }

                    val needsAttention = if (sort == GradeSort.NONE) {
                        keyed.filter { (_, row) -> (progressByStudent[row.student.id]?.progress ?: Int.MAX_VALUE) < NeedsAttentionThreshold }
                    } else {
                        emptyList()
                    }

                    if (needsAttention.isNotEmpty() && needsAttention.size < sortedRows.size) {
                        item { SectionLabel("Perlu Perhatian", modifier = Modifier.padding(horizontal = 20.dp)) }
                        items(needsAttention, key = { it.first }) { (_, row) ->
                            GradebookStudentCard(
                                row = row,
                                items = gradebook.items,
                                progress = progressByStudent[row.student.id],
                                totals = progressTotals,
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                        }
                        item { SectionLabel("Siswa Lainnya", modifier = Modifier.padding(horizontal = 20.dp)) }
                        items(keyed - needsAttention.toSet(), key = { it.first }) { (_, row) ->
                            GradebookStudentCard(
                                row = row,
                                items = gradebook.items,
                                progress = progressByStudent[row.student.id],
                                totals = progressTotals,
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                        }
                    } else {
                        items(keyed, key = { it.first }) { (_, row) ->
                            GradebookStudentCard(
                                row = row,
                                items = gradebook.items,
                                progress = progressByStudent[row.student.id],
                                totals = progressTotals,
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) } // clears the export FAB
                }
            }
        }
    }
    }
}

/**
 * Shared chrome for every tab filter button — same bordered-circle button and dropdown as the letter
 * list's search filter, so all filter affordances in the app look and behave identically. [menuContent]
 * is handed a `closeMenu` callback to invoke after a selection instead of managing its own expanded state.
 */
@Composable
private fun FilterIconButton(
    active: Boolean,
    contentDescription: String,
    menuContent: @Composable (closeMenu: () -> Unit) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box {
        IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (active) Primary.copy(alpha = 0.12f) else BackgroundPaperLight)
                .border(1.dp, if (active) Primary else DividerLight, CircleShape),
        ) {
            Icon(
                imageVector = Icons.Filled.FilterList,
                contentDescription = contentDescription,
                tint = if (active) Primary else TextSecondaryLight,
                modifier = Modifier.size(20.dp),
            )
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = BackgroundPaperLight,
        ) {
            menuContent { menuExpanded = false }
        }
    }
}

@Composable
private fun FilterMenuItem(label: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                fontSize = 14.sp,
                fontFamily = CustomFontFamily,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) Primary else TextPrimaryLight,
            )
        },
        onClick = onClick,
        trailingIcon = {
            if (selected) {
                Icon(imageVector = Icons.Filled.Check, contentDescription = null, tint = Primary, modifier = Modifier.size(18.dp))
            }
        },
    )
}

@Composable
private fun GradeFilterButton(sort: GradeSort, onSortChange: (GradeSort) -> Unit) {
    FilterIconButton(active = sort != GradeSort.NONE, contentDescription = "Filter nilai") { closeMenu ->
        FilterMenuItem(label = "Nilai Tertinggi", selected = sort == GradeSort.HIGHEST) {
            onSortChange(GradeSort.HIGHEST); closeMenu()
        }
        FilterMenuItem(label = "Nilai Terendah", selected = sort == GradeSort.LOWEST) {
            onSortChange(GradeSort.LOWEST); closeMenu()
        }
        if (sort != GradeSort.NONE) {
            HorizontalDivider(color = DividerLight)
            FilterMenuItem(label = "Urutan Bawaan", selected = false) {
                onSortChange(GradeSort.NONE); closeMenu()
            }
        }
    }
}

private enum class NameSort { NONE, AZ, ZA }

@Composable
private fun MemberFilterButton(
    nameSort: NameSort,
    onNameSortChange: (NameSort) -> Unit,
    rombelOptions: List<String>,
    selectedRombel: String?,
    onRombelChange: (String?) -> Unit,
) {
    val active = nameSort != NameSort.NONE || selectedRombel != null

    FilterIconButton(active = active, contentDescription = "Filter anggota") { closeMenu ->
        FilterMenuItem(label = "Nama A-Z", selected = nameSort == NameSort.AZ) {
            onNameSortChange(NameSort.AZ); closeMenu()
        }
        FilterMenuItem(label = "Nama Z-A", selected = nameSort == NameSort.ZA) {
            onNameSortChange(NameSort.ZA); closeMenu()
        }

        if (rombelOptions.isNotEmpty()) {
            HorizontalDivider(color = DividerLight)
            FilterMenuItem(label = "Semua Rombel", selected = selectedRombel == null) {
                onRombelChange(null); closeMenu()
            }
            rombelOptions.forEach { rombel ->
                FilterMenuItem(label = rombel, selected = selectedRombel == rombel) {
                    onRombelChange(rombel); closeMenu()
                }
            }
        }

        if (active) {
            HorizontalDivider(color = DividerLight)
            FilterMenuItem(label = "Atur Ulang Filter", selected = false) {
                onNameSortChange(NameSort.NONE); onRombelChange(null); closeMenu()
            }
        }
    }
}

package com.android.feature.lms.ui.coursedetail

import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.CourseDetail
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.domain.model.SubmissionStatus

enum class CourseTab(val label: String) {
    FORUM("Forum"),
    MATERIALS("Materi"),
    ASSIGNMENTS("Tugas"),
}

data class TabData<T>(
    val isLoading: Boolean = false,
    val items: List<T> = emptyList(),
    val error: String? = null,
    val loaded: Boolean = false,
)

/**
 * One post in the Forum feed — a material or an assignment, merged into a single stream.
 *
 * There is no announcements API, so the feed is synthesized client-side from the two lists the
 * course already loads.
 */
sealed interface CourseFeedItem {
    val id: String

    /**
     * ISO-8601 date this post is ordered by. Blank when unknown, which sorts it last.
     *
     * [postedDate] is the honest "when was this published" value and may be null for assignments;
     * see [AssignmentPost.showsDueDateAsTimestamp].
     */
    val sortKey: String

    data class MaterialPost(val material: Material) : CourseFeedItem {
        override val id: String get() = "material-${material.id}"
        override val sortKey: String get() = material.createdAt.orEmpty()
    }

    data class AssignmentPost(val assignment: Assignment) : CourseFeedItem {
        override val id: String get() = "assignment-${assignment.id}"
        override val sortKey: String get() = (assignment.createdAt ?: assignment.dueDate).orEmpty()

        /**
         * True when the API gave us no posted date and the timestamp shown is the deadline instead.
         * The row labels it "Tenggat" rather than "Diposting" so the two are never confused.
         */
        val showsDueDateAsTimestamp: Boolean get() = assignment.createdAt.isNullOrBlank()
    }
}

data class CourseDetailUiState(
    val isLoadingHeader: Boolean = false,
    val isRefreshing: Boolean = false,
    val course: CourseDetail? = null,
    val selectedTab: CourseTab = CourseTab.FORUM,
    val materials: TabData<Material> = TabData(),
    val assignments: TabData<Assignment> = TabData(),
) {
    /** Forum needs both lists, so it is only ready once neither is still doing its first load. */
    val isFeedLoading: Boolean
        get() = (materials.isLoading && !materials.loaded) || (assignments.isLoading && !assignments.loaded)

    /** Surfaced only when the feed has nothing to show; a partial feed beats an error page. */
    val feedError: String?
        get() = if (feed.isEmpty()) materials.error ?: assignments.error else null

    /** Newest first. Posts with no usable date sort last rather than jumping to the top. */
    val feed: List<CourseFeedItem>
        get() = (
            materials.items.map { CourseFeedItem.MaterialPost(it) } +
                assignments.items.map { CourseFeedItem.AssignmentPost(it) }
            ).sortedByDescending { it.sortKey }

    /**
     * Assignments the student still owes, soonest deadline first — the Forum's "what do I do next"
     * card. Overdue work sorts to the top, which is where it belongs.
     */
    val outstanding: List<Assignment>
        get() = assignments.items
            .filter { it.status == SubmissionStatus.NOT_SUBMITTED || it.status == SubmissionStatus.DRAFT }
            .filter { !it.dueDate.isNullOrBlank() }
            .sortedBy { it.dueDate }

    /** Materials in their teacher-assigned topic buckets; untopiced ones fall into a trailing null group. */
    val materialsByTopic: List<Pair<String?, List<Material>>>
        get() = materials.items
            .groupBy { it.topicName?.takeIf { name -> name.isNotBlank() } }
            .toList()
            .sortedBy { (topic, _) -> if (topic == null) 1 else 0 }
}

/**
 * One-off UI effects (navigation) — replayed once, never part of state.
 * User intents are plain public functions on [CourseDetailViewModel], not a sealed Event.
 */
sealed interface CourseDetailEffect {
    data class NavigateToMaterial(val materialId: String) : CourseDetailEffect
    data class NavigateToAssignment(val assignmentId: String) : CourseDetailEffect
    data object NavigateBack : CourseDetailEffect
}

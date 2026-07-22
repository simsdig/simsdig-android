package com.android.feature.lms.ui.coursedetail

import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.domain.model.SubmissionStatus
import com.android.feature.lms.domain.model.Topic

/**
 * One entry in a topic's classwork list — a material or an assignment, merged so the Pembelajaran
 * tab can render one topic-grouped list instead of separate Materi/Tugas tabs (iOS parity: no Kuis
 * case since Android has no quiz feature yet).
 */
sealed interface ClassworkItem {
    val id: String
    val topicId: String?
    val order: Int
    val title: String
    val isCompleted: Boolean

    data class MaterialWork(val material: Material) : ClassworkItem {
        override val id get() = "m-${material.id}"
        override val topicId get() = material.topicId
        override val order get() = material.order
        override val title get() = material.title
        override val isCompleted get() = material.isCompleted
    }

    data class AssignmentWork(val assignment: Assignment) : ClassworkItem {
        override val id get() = "a-${assignment.id}"
        override val topicId get() = assignment.topicId
        override val order get() = assignment.order
        override val title get() = assignment.title

        // "Done" means the student has turned something in — a DRAFT is still outstanding.
        override val isCompleted
            get() = assignment.status != SubmissionStatus.NOT_SUBMITTED && assignment.status != SubmissionStatus.DRAFT
    }
}

/** A rendered classwork section: a topic (or the ungrouped "#" feed) plus its order-sorted items. */
data class ClassworkSection(
    val id: String,
    val title: String,
    val items: List<ClassworkItem>,
) {
    val completedCount: Int get() = items.count { it.isCompleted }
}

/**
 * Merge materials + assignments into topic-grouped, order-sorted sections — mirrors iOS's
 * `CourseDetailModel.sections`. `order` is scoped per group (per topic, or per ungrouped feed), not a
 * single course-wide sequence (confirmed against the backend), so items are only ever sorted within
 * the group they already belong to.
 */
fun buildClassworkSections(
    topics: List<Topic>,
    materials: List<Material>,
    assignments: List<Assignment>,
): List<ClassworkSection> {
    val all: List<ClassworkItem> = materials.map(ClassworkItem::MaterialWork) +
        assignments.map(ClassworkItem::AssignmentWork)

    val sections = mutableListOf<ClassworkSection>()

    val untopiced = all.filter { it.topicId == null }.sortedBy { it.order }
    if (untopiced.isNotEmpty()) {
        sections += ClassworkSection(id = "untopiced", title = "#", items = untopiced)
    }

    topics.sortedBy { it.order }.forEach { topic ->
        val items = all.filter { it.topicId == topic.id }.sortedBy { it.order }
        if (items.isNotEmpty()) {
            sections += ClassworkSection(id = topic.id, title = topic.title, items = items)
        }
    }

    return sections
}

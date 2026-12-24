package com.android.feature.lms.ui.teacher.coursedetail

import com.android.feature.lms.domain.model.ClassworkKind
import com.android.feature.lms.domain.model.ReorderClassworkEntry
import com.android.feature.lms.ui.coursedetail.ClassworkItem

/** Where every item and topic sits, the way the server stores it. [items] is keyed by [ClassworkItem.id]. */
internal data class ClassworkOrder(
    val items: Map<String, ReorderClassworkEntry>,
    val topics: Map<String, ReorderClassworkEntry>,
) {
    fun itemsIn(topicId: String?): List<String> =
        items.entries.filter { it.value.topicId == topicId }.sortedBy { it.value.order }.map { it.key }

    /** Puts [itemIds] into the topic, numbered from 0. */
    fun withItems(topicId: String?, itemIds: List<String>): ClassworkOrder = copy(
        items = items + itemIds.withIndex().associate { (index, id) ->
            id to items.getValue(id).copy(order = index, topicId = topicId)
        },
    )

    fun withTopics(topicIds: List<String>): ClassworkOrder = copy(
        topics = topics + topicIds.withIndex().associate { (index, id) -> id to topics.getValue(id).copy(order = index) },
    )

    /** What to send so that the server has this order: every touched topic whole, a topic an item left included. */
    fun changesSince(saved: ClassworkOrder): List<ReorderClassworkEntry> {
        val touched = items.filter { (id, entry) -> saved.items[id] != entry }
            .flatMap { (id, entry) -> listOf(entry.topicId, saved.items[id]?.topicId) }
            .distinct()
        val movedItems = touched.flatMap { topicId -> itemsIn(topicId).map(items::getValue) }
        // The screen hides an empty topic, so it is sent only if its own place changed.
        val movedTopics = if (topics == saved.topics) {
            emptyList()
        } else {
            topics.filter { (id, entry) -> saved.topics[id] != entry || itemsIn(id).isNotEmpty() }.values
        }
        return movedItems + movedTopics.sortedBy { it.order }
    }
}

internal val TeacherCourseDetailUiState.classworkOrder: ClassworkOrder
    get() {
        val all = materials.data.orEmpty().map(ClassworkItem::MaterialWork) +
            assignments.data.orEmpty().map(ClassworkItem::AssignmentWork) +
            quizzes.data.orEmpty().map(ClassworkItem::QuizWork)
        return ClassworkOrder(
            items = all.associate { it.id to it.toEntry() },
            // TOPIC entries carry the order only; the server ignores topicId for them.
            topics = topics.data.orEmpty().associate {
                it.id to ReorderClassworkEntry(ClassworkKind.TOPIC, it.id, it.order, topicId = null)
            },
        )
    }

internal fun TeacherCourseDetailUiState.withOrder(order: ClassworkOrder): TeacherCourseDetailUiState = copy(
    topics = topics.copy(
        data = topics.data?.map { topic -> order.topics[topic.id]?.let { topic.copy(order = it.order) } ?: topic },
    ),
    materials = materials.copy(
        data = materials.data?.map { material ->
            order.items[ClassworkItem.MaterialWork(material).id]
                ?.let { material.copy(order = it.order, topicId = it.topicId) } ?: material
        },
    ),
    assignments = assignments.copy(
        data = assignments.data?.map { assignment ->
            order.items[ClassworkItem.AssignmentWork(assignment).id]
                ?.let { assignment.copy(order = it.order, topicId = it.topicId) } ?: assignment
        },
    ),
    quizzes = quizzes.copy(
        data = quizzes.data?.map { quiz ->
            order.items[ClassworkItem.QuizWork(quiz).id]
                ?.let { quiz.copy(order = it.order, topicId = it.topicId) } ?: quiz
        },
    ),
)

private fun ClassworkItem.toEntry(): ReorderClassworkEntry = when (this) {
    is ClassworkItem.MaterialWork -> ReorderClassworkEntry(ClassworkKind.MATERIAL, material.id, order, topicId)
    is ClassworkItem.AssignmentWork -> ReorderClassworkEntry(ClassworkKind.ASSIGNMENT, assignment.id, order, topicId)
    is ClassworkItem.QuizWork -> ReorderClassworkEntry(ClassworkKind.QUIZ, quiz.id, order, topicId)
}

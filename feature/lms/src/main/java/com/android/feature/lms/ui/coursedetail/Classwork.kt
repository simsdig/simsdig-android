package com.android.feature.lms.ui.coursedetail

import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.SubmissionStatus
import com.android.feature.lms.domain.model.Topic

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

        // A DRAFT is still outstanding.
        override val isCompleted
            get() = assignment.status != SubmissionStatus.NOT_SUBMITTED && assignment.status != SubmissionStatus.DRAFT
    }

    data class QuizWork(val quiz: Quiz) : ClassworkItem {
        override val id get() = "q-${quiz.id}"
        override val topicId get() = quiz.topicId
        override val order get() = quiz.order
        override val title get() = quiz.title

        // IN_PROGRESS is still outstanding; LOCKED counts as handed in.
        override val isCompleted
            get() = quiz.myLastAttempt?.status?.isHandedIn == true
    }
}

data class ClassworkSection(
    val id: String,
    val title: String,
    val items: List<ClassworkItem>,
) {
    val completedCount: Int get() = items.count { it.isCompleted }
}

// `order` is scoped per topic (or per ungrouped feed), not course-wide: sort only within a group.
fun buildClassworkSections(
    topics: List<Topic>,
    materials: List<Material>,
    assignments: List<Assignment>,
    quizzes: List<Quiz> = emptyList(),
): List<ClassworkSection> {
    val all: List<ClassworkItem> = materials.map(ClassworkItem::MaterialWork) +
        assignments.map(ClassworkItem::AssignmentWork) +
        quizzes.map(ClassworkItem::QuizWork)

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

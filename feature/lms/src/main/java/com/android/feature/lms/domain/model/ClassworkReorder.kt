package com.android.feature.lms.domain.model

/** `kind` values the classwork reorder endpoint accepts. Android only ever moves its own kinds. */
enum class ClassworkKind { MATERIAL, ASSIGNMENT }

/**
 * One entry of a `PATCH /courses/{id}/classwork/reorder` request — a material/assignment's new
 * `order` within [topicId] (null = the ungrouped "#" feed). `topicId` doubles as a move when it
 * differs from the item's current topic, but Android's UI only reorders within one section.
 */
data class ReorderClassworkEntry(
    val kind: ClassworkKind,
    val id: String,
    val order: Int,
    val topicId: String?,
)

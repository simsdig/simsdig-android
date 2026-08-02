package com.android.feature.lms.domain.model

/**
 * `kind` values the classwork reorder endpoint accepts. `TOPIC` entries carry `order` only;
 * `topicId` is ignored for them.
 */
enum class ClassworkKind { TOPIC, MATERIAL, ASSIGNMENT, QUIZ }

/**
 * One entry of a `PATCH /courses/{id}/classwork/reorder` request — a material/assignment's new
 * `order` within [topicId] (null = the ungrouped "#" feed), or a topic's own new `order` (topicId
 * ignored). `topicId` doubles as a move when it differs from the item's current topic, but
 * Android's UI only reorders classwork within one section, and topics amongst themselves.
 */
data class ReorderClassworkEntry(
    val kind: ClassworkKind,
    val id: String,
    val order: Int,
    val topicId: String?,
)

package com.android.feature.lms.domain.model

enum class ClassworkKind { TOPIC, MATERIAL, ASSIGNMENT, QUIZ }

data class ReorderClassworkEntry(
    val kind: ClassworkKind,
    val id: String,
    val order: Int,
    val topicId: String?,
)

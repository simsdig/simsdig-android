package com.android.feature.lms.domain.model

enum class GradebookItemKind {
    QUIZ, ASSIGNMENT;

    companion object {
        fun fromString(value: String?): GradebookItemKind = when (value?.uppercase()) {
            "QUIZ" -> QUIZ
            else -> ASSIGNMENT
        }
    }
}

data class GradebookItem(
    val id: String,
    val kind: GradebookItemKind,
    val title: String,
    val maxScore: Int = 100,
    val label: String? = null,
) {
    val shortTitle: String get() = label ?: title
}

data class GradebookRow(
    val student: MemberRef,
    val scores: Map<String, Int?> = emptyMap(), // itemId to score; null = not yet scored
    val average: Double? = null,
    val missing: Set<String> = emptySet(), // itemIds whose 0 is an auto-zero
)

data class Gradebook(
    val items: List<GradebookItem> = emptyList(),
    val rows: List<GradebookRow> = emptyList(),
)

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

/** One scoreable column in the gradebook matrix — an existing quiz or assignment. Read-only here. */
data class GradebookItem(
    val id: String,
    val kind: GradebookItemKind,
    val title: String,
    val maxScore: Int = 100,
    val label: String? = null, // short "Tugas 1" / "Kuis 2", null when the server sends none
) {
    /** What the row leads with: the short label, or the full title on a server without labels. */
    val shortTitle: String get() = label ?: title
}

data class GradebookRow(
    val student: MemberRef,
    val scores: Map<String, Int?> = emptyMap(), // itemId -> score (0..100), null = not yet scored
    val average: Double? = null,
    val missing: Set<String> = emptySet(), // itemIds whose 0 is an auto-zero for a missed hand-in
)

/** GET /courses/{id}/gradebook result. */
data class Gradebook(
    val items: List<GradebookItem> = emptyList(),
    val rows: List<GradebookRow> = emptyList(),
)

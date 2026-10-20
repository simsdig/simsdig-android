package com.android.feature.lms.ui.teacher.components

/** What one item's score shows in a student's "Rincian Nilai" list. */
sealed interface GradebookCell {
    /** No score yet, shown as "-". */
    data object Empty : GradebookCell

    /** A score the teacher (or the quiz) gave, including a real 0. */
    data class Scored(val score: Int) : GradebookCell

    /** The server's auto-zero for a hand-in missed past its deadline: "0" plus "Tidak mengumpulkan". */
    data object Missing : GradebookCell
}

/**
 * The flag only counts beside the 0 the server sends with it: a real grade always replaces the
 * auto-zero, and a flag without a score never invents a 0 the average does not count.
 */
fun gradebookCell(score: Int?, missing: Boolean): GradebookCell = when {
    missing && score == 0 -> GradebookCell.Missing
    score == null -> GradebookCell.Empty
    else -> GradebookCell.Scored(score)
}

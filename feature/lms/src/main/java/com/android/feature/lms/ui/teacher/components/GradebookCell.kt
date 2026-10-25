package com.android.feature.lms.ui.teacher.components

sealed interface GradebookCell {
    data object Empty : GradebookCell

    data class Scored(val score: Int) : GradebookCell

    data object Missing : GradebookCell
}

// The server's auto-zero for a missed hand-in: the flag only counts beside that 0, and a real grade
// always replaces it.
fun gradebookCell(score: Int?, missing: Boolean): GradebookCell = when {
    missing && score == 0 -> GradebookCell.Missing
    score == null -> GradebookCell.Empty
    else -> GradebookCell.Scored(score)
}

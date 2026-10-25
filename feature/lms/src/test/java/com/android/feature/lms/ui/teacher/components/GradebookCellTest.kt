package com.android.feature.lms.ui.teacher.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** An auto-zero (web SG-239) must never render the same as a 0 the teacher gave. */
class GradebookCellTest {

    @Test
    fun `no score is empty`() {
        assertEquals(GradebookCell.Empty, gradebookCell(score = null, missing = false))
    }

    @Test
    fun `a real zero stays a plain score`() {
        assertEquals(GradebookCell.Scored(0), gradebookCell(score = 0, missing = false))
    }

    @Test
    fun `a flagged zero is missing`() {
        assertEquals(GradebookCell.Missing, gradebookCell(score = 0, missing = true))
    }

    @Test
    fun `a flag without a score stays empty`() {
        assertEquals(GradebookCell.Empty, gradebookCell(score = null, missing = true))
    }

    @Test
    fun `a real grade wins over a stray flag`() {
        assertEquals(GradebookCell.Scored(85), gradebookCell(score = 85, missing = true))
    }
}

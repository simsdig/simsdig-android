package com.android.core.assessment.integrity

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One report per leave of the app, shared by the exam runner and a strict quiz. A single leave can
 * dispatch several ON_STOPs, and each report costs the student a warning, so the gate stays shut
 * until the student is back and outside the coalescing window.
 */
class AppLeaveReportGateTest {

    private var now = 10_000L
    private val gate = AppLeaveReportGate(now = { now })

    @Test
    fun `the first leave is reported`() {
        assertTrue(gate.tryOpen())
    }

    @Test
    fun `a second stop before coming back is the same leave`() {
        gate.tryOpen()
        now += 60_000

        assertFalse(gate.tryOpen())
    }

    @Test
    fun `after coming back, a later leave is a new one`() {
        gate.tryOpen()
        gate.onReturn()
        now += AppLeaveReportGate.DEFAULT_WINDOW_MS

        assertTrue(gate.tryOpen())
    }

    /** A stop, start, stop flicker that technically passed through the foreground. */
    @Test
    fun `a leave inside the window after coming back is not reported`() {
        gate.tryOpen()
        gate.onReturn()
        now += AppLeaveReportGate.DEFAULT_WINDOW_MS - 1

        assertFalse(gate.tryOpen())
    }

    /** The exam's original state started at 0, so a clock still under the window refuses too. */
    @Test
    fun `a clock still inside the first window refuses the very first leave`() {
        val early = AppLeaveReportGate(now = { 1_000L })

        assertFalse(early.tryOpen())
    }
}

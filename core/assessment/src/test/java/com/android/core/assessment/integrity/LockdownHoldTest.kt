package com.android.core.assessment.integrity

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The lockdown only switches off what it switched on. Every quiz screen hosts it, strict or not,
 * and a release it never earned would break edge-to-edge, drop a school's kiosk lock task or clear
 * someone else's FLAG_SECURE.
 */
class LockdownHoldTest {

    @Test
    fun `a screen that never locked down releases nothing`() {
        val hold = LockdownHold()

        assertFalse(hold.takeWindow(false))
        assertFalse(hold.takeLockTask(false))
    }

    @Test
    fun `a held lockdown is released once`() {
        val hold = LockdownHold()
        hold.takeWindow(true)
        hold.takeLockTask(true)

        assertTrue(hold.takeWindow(false))
        assertTrue(hold.takeLockTask(false))
        assertFalse("already released", hold.takeWindow(false))
        assertFalse("already released", hold.takeLockTask(false))
    }

    /** A return to the app re-applies the lockdown: the student may have shed it on the way out. */
    @Test
    fun `an active lockdown is applied again every time`() {
        val hold = LockdownHold()

        assertTrue(hold.takeWindow(true))
        assertTrue(hold.takeWindow(true))
    }

    @Test
    fun `the window and lock task halves are held apart`() {
        val hold = LockdownHold()
        hold.takeWindow(true)

        assertFalse("lock task was never asked for", hold.takeLockTask(false))
        assertTrue(hold.takeWindow(false))
    }

    /** SG-30: re-asking on the pinning tier can put the confirmation up over a pinned screen. */
    @Test
    fun `a lock task already in force is not asked for again`() {
        val hold = LockdownHold()
        hold.takeLockTask(true)

        assertFalse(hold.takeLockTask(true, inForce = true))
        assertTrue("still this hold's to release", hold.takeLockTask(false))
    }

    /** SG-30: the new activity after a recreation releases the pin the old one kept. */
    @Test
    fun `a new hold takes over a pin in force and releases it`() {
        val hold = LockdownHold()

        assertFalse("not asked for again", hold.takeLockTask(true, inForce = true))
        assertTrue(hold.takeLockTask(false))
        assertFalse("already released", hold.takeLockTask(false))
    }

    /** SG-278: the attempt locked while the confirmation was open, and the student accepted it. */
    @Test
    fun `a pin that lands after the release is released once`() {
        val hold = LockdownHold()
        hold.takeLockTask(true)
        assertTrue(hold.takeLockTask(false, inForce = false))

        assertTrue(hold.owesLateLockTask)
        assertFalse("the confirmation is still open", hold.takeLateLockTask(inForce = false))
        assertTrue(hold.owesLateLockTask)
        assertTrue(hold.takeLateLockTask(inForce = true))
        assertFalse(hold.owesLateLockTask)
        assertFalse("already released", hold.takeLateLockTask(inForce = true))
    }

    @Test
    fun `a pin released while in force owes no late release`() {
        val hold = LockdownHold()
        hold.takeLockTask(true)
        hold.takeLockTask(false, inForce = true)

        assertFalse(hold.takeLateLockTask(inForce = true))
    }

    /** A school's kiosk lock task on a screen that never asked for one is never this hold's. */
    @Test
    fun `a screen that never asked for lock task owes no late release`() {
        val hold = LockdownHold()
        hold.takeLockTask(false, inForce = false)

        assertFalse(hold.takeLateLockTask(inForce = true))
    }

    @Test
    fun `activating again forgets a late release`() {
        val hold = LockdownHold()
        hold.takeLockTask(true)
        hold.takeLockTask(false, inForce = false)
        hold.takeLockTask(true, inForce = true)

        assertFalse("the pin is the attempt's again", hold.takeLateLockTask(inForce = true))
        assertTrue(hold.takeLockTask(false, inForce = true))
    }
}

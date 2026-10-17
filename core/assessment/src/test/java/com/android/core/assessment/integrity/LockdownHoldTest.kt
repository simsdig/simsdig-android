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
}
